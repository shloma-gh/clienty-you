using System;
using System.Collections.Generic;
using System.IO;
using System.Net;
using System.Reflection;
using System.Text;
using System.Text.RegularExpressions;

namespace ClientyYou.Windows
{
    public static class RoutingLists
    {
        private const int MaxBytes = 4 * 1024 * 1024;
        private const int MaxRules = 50000;

        public static string EnsureGeoSet(bool site, string name)
        {
            string tag = (site ? "geosite-" : "geoip-") + name;
            string dir = Path.Combine(StateStorage.DataDir, "geo");
            Directory.CreateDirectory(dir);
            string path = Path.Combine(dir, tag + ".srs");
            if (File.Exists(path) && new FileInfo(path).Length > 0) return path;
            using (var output = new MemoryStream())
            {
                Stream input = tag == "geoip-ru" ? Assembly.GetExecutingAssembly().GetManifestResourceStream("geoip-ru.srs") : null;
                if (input == null)
                {
                    var request = (HttpWebRequest)WebRequest.Create("https://raw.githubusercontent.com/SagerNet/" + (site ? "sing-geosite" : "sing-geoip") + "/rule-set/" + tag + ".srs");
                    request.Timeout = 15000; request.ReadWriteTimeout = 15000;
                    using (var response = request.GetResponse())
                    {
                        if (response.ResponseUri.Scheme != "https") throw new InvalidDataException("Небезопасный редирект Geo");
                        using (var stream = response.GetResponseStream()) CopyGeo(stream, output);
                    }
                }
                else using (input) CopyGeo(input, output);
                if (output.Length == 0) throw new InvalidDataException("Пустой Geo-набор " + tag);
                File.WriteAllBytes(path, output.ToArray());
            }
            return path;
        }

        private static void CopyGeo(Stream input, Stream output)
        {
            var buffer = new byte[8192]; int n;
            while ((n = input.Read(buffer, 0, buffer.Length)) > 0)
            {
                if (output.Length + n > 32 * 1024 * 1024) throw new InvalidDataException("Geo-набор больше 32 МБ");
                output.Write(buffer, 0, n);
            }
        }

        public static RoutingRule Parse(string input, RuleMatchType fallback, RuleAction action)
        {
            string value = input.Trim();
            var prefixes = new Dictionary<string, RuleMatchType>(StringComparer.OrdinalIgnoreCase) {
                { "domain", RuleMatchType.DomainSuffix }, { "full", RuleMatchType.DomainExact },
                { "keyword", RuleMatchType.DomainKeyword }, { "regexp", RuleMatchType.DomainRegex },
                { "ip", RuleMatchType.IpCidr }, { "geoip", RuleMatchType.GeoIp }, { "geosite", RuleMatchType.GeoSite },
                { "port", RuleMatchType.Port }, { "network", RuleMatchType.Network }, { "list", RuleMatchType.List }
            };
            var match = Regex.Match(value, "^([a-z]+):(.+)$", RegexOptions.IgnoreCase);
            RuleMatchType type;
            if (match.Success && prefixes.TryGetValue(match.Groups[1].Value, out type))
            {
                value = match.Groups[2].Value.Trim();
                if (type == RuleMatchType.List && value.StartsWith("(") && value.EndsWith(")"))
                    value = value.Substring(1, value.Length - 2).Trim();
            }
            else type = fallback;
            if (value.Length == 0) throw new InvalidDataException("Пустое правило");
            return new RoutingRule { MatchType = type, Pattern = value, Action = action };
        }

        public static IList<RoutingRule> Resolve(IList<RoutingRule> rules)
        {
            var result = new List<RoutingRule>();
            foreach (var rule in rules ?? new List<RoutingRule>())
            {
                if (!rule.Enabled) continue;
                if (rule.MatchType != RuleMatchType.List) result.Add(rule);
                else
                {
                    string source = rule.Pattern.Trim();
                    if (source.StartsWith("(") && source.EndsWith(")")) source = source.Substring(1, source.Length - 2);
                    string contents = Read(source);
                    int lineNo = 0;
                    foreach (string line in contents.Split('\n'))
                    {
                        lineNo++;
                        string text = line.Trim().TrimStart('\ufeff');
                        if (text.Length == 0 || text.StartsWith("#") || text.StartsWith("//")) continue;
                        if (text.StartsWith("||") && text.EndsWith("^")) text = "domain:" + text.Substring(2, text.Length - 3);
                        var fallback = Regex.IsMatch(text, @"^[0-9a-fA-F:.]+(/[0-9]+)?$") ? RuleMatchType.IpCidr : RuleMatchType.DomainSuffix;
                        var item = Parse(text, fallback, rule.Action);
                        if (item.MatchType == RuleMatchType.List) throw new InvalidDataException("Вложенный list: не поддерживается, строка " + lineNo);
                        if (text.Length > 2048) throw new InvalidDataException("Слишком длинная строка " + lineNo);
                        result.Add(item);
                        if (result.Count > MaxRules) throw new InvalidDataException("Слишком много правил");
                    }
                }
            }
            return result;
        }

        private static string Read(string source)
        {
            Uri uri;
            if (Uri.TryCreate(source, UriKind.Absolute, out uri) && (uri.Scheme == "https" || uri.Scheme == "http"))
            {
                if (uri.Scheme != "https") throw new InvalidDataException("Для списка нужен HTTPS");
                if (uri.Host.Equals("github.com", StringComparison.OrdinalIgnoreCase))
                {
                    var parts = uri.AbsolutePath.Trim('/').Split('/');
                    if (parts.Length >= 5 && parts[2] == "blob")
                        uri = new Uri("https://raw.githubusercontent.com/" + parts[0] + "/" + parts[1] + "/" + string.Join("/", parts, 3, parts.Length - 3));
                }
                var request = (HttpWebRequest)WebRequest.Create(uri);
                request.Timeout = 15000; request.ReadWriteTimeout = 15000;
                request.UserAgent = "ClientyYou";
                using (var response = request.GetResponse())
                {
                    if (response.ResponseUri.Scheme != "https") throw new InvalidDataException("Небезопасный редирект");
                    using (var stream = response.GetResponseStream()) return ReadBounded(stream);
                }
            }
            if (source.Contains("://")) throw new InvalidDataException("Неподдерживаемый адрес списка");
            using (var stream = File.OpenRead(source)) return ReadBounded(stream);
        }

        private static string ReadBounded(Stream stream)
        {
            using (var output = new MemoryStream())
            {
                var buffer = new byte[8192]; int n;
                while ((n = stream.Read(buffer, 0, buffer.Length)) > 0)
                {
                    if (output.Length + n > MaxBytes) throw new InvalidDataException("Список больше 4 МБ");
                    output.Write(buffer, 0, n);
                }
                return Encoding.UTF8.GetString(output.ToArray());
            }
        }
    }
}

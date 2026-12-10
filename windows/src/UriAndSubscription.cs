using System;
using System.Collections.Generic;
using System.Linq;
using System.Net;
using System.Net.Http;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

namespace ClientyYou.Windows
{
    public class SubscriptionFetchResult
    {
        public List<VpnNode> Nodes { get; set; }
        public string SuggestedName { get; set; }
        public long? UploadBytes { get; set; }
        public long? DownloadBytes { get; set; }
        public long? TotalBytes { get; set; }
        public long? ExpireEpochSec { get; set; }
        public string Error { get; set; }

        public SubscriptionFetchResult()
        {
            Nodes = new List<VpnNode>();
        }
    }

    public static class UriConfigParser
    {
        private static readonly JavaScriptSerializer Json = new JavaScriptSerializer();

        public static List<VpnNode> ParseBatch(string rawInput)
        {
            var result = new List<VpnNode>();
            if (string.IsNullOrWhiteSpace(rawInput)) return result;
            var trimmed = rawInput.Trim();

            if (trimmed.IndexOf("[Interface]", StringComparison.OrdinalIgnoreCase) >= 0 &&
                trimmed.IndexOf("[Peer]", StringComparison.OrdinalIgnoreCase) >= 0)
            {
                var wg = ParseWireGuardIni(trimmed);
                if (wg != null) result.Add(wg);
                return result;
            }

            IEnumerable<string> lines;
            if (!trimmed.Contains("://"))
            {
                var decoded = DecodeBase64Safe(trimmed);
                lines = decoded != null ? decoded.Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries) : new string[0];
            }
            else
            {
                lines = trimmed.Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries);
            }

            foreach (var rawLine in lines)
            {
                var clean = rawLine.Trim();
                if (string.IsNullOrEmpty(clean) || clean.StartsWith("#") || clean.StartsWith("//")) continue;
                var node = ParseSingleUri(clean);
                if (node != null) result.Add(node);
            }
            return result;
        }

        public static VpnNode ParseSingleUri(string raw)
        {
            try
            {
                if (raw.StartsWith("vless://", StringComparison.OrdinalIgnoreCase)) return ParseVlessOrTrojan(raw, ProtocolType.VLESS);
                if (raw.StartsWith("trojan://", StringComparison.OrdinalIgnoreCase)) return ParseVlessOrTrojan(raw, ProtocolType.Trojan);
                if (raw.StartsWith("vmess://", StringComparison.OrdinalIgnoreCase)) return ParseVmess(raw);
                if (raw.StartsWith("ss://", StringComparison.OrdinalIgnoreCase)) return ParseShadowsocks(raw);
                if (raw.StartsWith("hy2://", StringComparison.OrdinalIgnoreCase) || raw.StartsWith("hysteria2://", StringComparison.OrdinalIgnoreCase)) return ParseHysteria2(raw);
                if (raw.StartsWith("tuic://", StringComparison.OrdinalIgnoreCase)) return ParseTuic(raw);
                if (raw.StartsWith("wg://", StringComparison.OrdinalIgnoreCase)) return ParseWgUri(raw);
                if (raw.StartsWith("ssh://", StringComparison.OrdinalIgnoreCase)) return ParseSimpleAuthUri(raw, ProtocolType.SSH);
                if (raw.StartsWith("socks5://", StringComparison.OrdinalIgnoreCase) || raw.StartsWith("socks://", StringComparison.OrdinalIgnoreCase)) return ParseSimpleAuthUri(raw, ProtocolType.SOCKS5);
                if (raw.StartsWith("http://", StringComparison.OrdinalIgnoreCase) || raw.StartsWith("https://", StringComparison.OrdinalIgnoreCase)) return ParseSimpleAuthUri(raw, ProtocolType.HTTP);
            }
            catch { }
            return null;
        }

        private static VpnNode ParseVlessOrTrojan(string raw, ProtocolType protocol)
        {
            var uri = new Uri(raw);
            if (string.IsNullOrWhiteSpace(uri.Host)) return null;
            int port = uri.Port > 0 ? uri.Port : 443;
            var q = ParseQuery(uri.Query);
            string frag = UrlDecode(uri.Fragment.TrimStart('#'));
            if (string.IsNullOrWhiteSpace(frag)) frag = uri.Host + ":" + port;

            var transport = TransportType.TCP;
            var typeStr = GetVal(q, "type").ToLowerInvariant();
            if (typeStr == "ws") transport = TransportType.WS;
            else if (typeStr == "grpc") transport = TransportType.GRPC;
            else if (typeStr == "httpupgrade") transport = TransportType.HTTPUpgrade;
            else if (typeStr == "splithttp" || typeStr == "xhttp") transport = TransportType.SplitHTTP;
            else if (typeStr == "quic") transport = TransportType.QUIC;

            var sec = SecurityLayer.TLS;
            var secStr = GetVal(q, "security").ToLowerInvariant();
            if (secStr == "reality") sec = SecurityLayer.Reality;
            else if (secStr == "none") sec = SecurityLayer.None;

            return new VpnNode
            {
                Name = frag,
                CountryCode = InferCountryCode(frag, uri.Host),
                Host = uri.Host,
                Port = port,
                Protocol = protocol,
                Transport = transport,
                Security = sec,
                Credential = UrlDecode(uri.UserInfo),
                Sni = OrDefault(GetVal(q, "sni"), uri.Host),
                PublicKey = GetVal(q, "pbk"),
                ShortId = GetVal(q, "sid"),
                Fingerprint = OrDefault(GetVal(q, "fp"), "chrome"),
                Alpn = OrDefault(GetVal(q, "alpn"), "h2,http/1.1"),
                Path = OrDefault(GetVal(q, "path"), "/"),
                ServiceName = GetVal(q, "serviceName"),
                Flow = GetVal(q, "flow")
            };
        }

        private static VpnNode ParseVmess(string raw)
        {
            var encoded = raw.Substring("vmess://".Length).Trim();
            var decoded = DecodeBase64Safe(encoded);
            if (string.IsNullOrEmpty(decoded)) return null;
            var obj = Json.Deserialize<Dictionary<string, object>>(decoded);
            if (obj == null) return null;

            string host = GetObjStr(obj, "add");
            if (string.IsNullOrWhiteSpace(host)) return null;
            int port = 443;
            int.TryParse(GetObjStr(obj, "port"), out port);
            if (port <= 0) port = 443;
            string ps = OrDefault(GetObjStr(obj, "ps"), host);
            string net = GetObjStr(obj, "net").ToLowerInvariant();
            string tls = GetObjStr(obj, "tls").ToLowerInvariant();

            var transport = TransportType.TCP;
            if (net == "ws") transport = TransportType.WS;
            else if (net == "grpc") transport = TransportType.GRPC;
            else if (net == "quic") transport = TransportType.QUIC;

            return new VpnNode
            {
                Name = ps,
                CountryCode = InferCountryCode(ps, host),
                Host = host,
                Port = port,
                Protocol = ProtocolType.VMess,
                Transport = transport,
                Security = tls == "tls" ? SecurityLayer.TLS : SecurityLayer.None,
                Credential = GetObjStr(obj, "id"),
                Sni = OrDefault(OrDefault(GetObjStr(obj, "sni"), GetObjStr(obj, "host")), host),
                Path = OrDefault(GetObjStr(obj, "path"), "/"),
                Cipher = OrDefault(GetObjStr(obj, "scy"), "auto")
            };
        }

        private static VpnNode ParseShadowsocks(string raw)
        {
            var body = raw.Substring("ss://".Length);
            int hashIdx = body.IndexOf('#');
            string frag = hashIdx >= 0 ? UrlDecode(body.Substring(hashIdx + 1)) : "Shadowsocks";
            if (string.IsNullOrWhiteSpace(frag)) frag = "Shadowsocks";
            string mainPart = hashIdx >= 0 ? body.Substring(0, hashIdx) : body;

            string method = "aes-256-gcm", pass = "", host = "";
            int port = 8388;

            if (mainPart.Contains("@"))
            {
                var parts = mainPart.Split(new[] { '@' }, 2);
                var userDec = DecodeBase64Safe(parts[0]) ?? parts[0];
                var mp = userDec.Split(new[] { ':' }, 2);
                method = mp[0];
                pass = mp.Length > 1 ? mp[1] : "";
                var hp = parts[1].Split('?')[0];
                int colon = hp.LastIndexOf(':');
                host = colon > 0 ? hp.Substring(0, colon) : hp;
                if (colon > 0) int.TryParse(hp.Substring(colon + 1), out port);
            }
            else
            {
                var dec = DecodeBase64Safe(mainPart);
                if (string.IsNullOrEmpty(dec) || !dec.Contains("@")) return null;
                var parts = dec.Split(new[] { '@' }, 2);
                var mp = parts[0].Split(new[] { ':' }, 2);
                method = mp[0];
                pass = mp.Length > 1 ? mp[1] : "";
                int colon = parts[1].LastIndexOf(':');
                host = colon > 0 ? parts[1].Substring(0, colon) : parts[1];
                if (colon > 0) int.TryParse(parts[1].Substring(colon + 1), out port);
            }

            if (string.IsNullOrWhiteSpace(host)) return null;
            return new VpnNode
            {
                Name = frag,
                CountryCode = InferCountryCode(frag, host),
                Host = host,
                Port = port > 0 ? port : 8388,
                Protocol = ProtocolType.Shadowsocks,
                Transport = TransportType.TCP,
                Security = SecurityLayer.None,
                Cipher = method,
                Credential = pass
            };
        }

        private static VpnNode ParseHysteria2(string raw)
        {
            var norm = raw.StartsWith("hysteria2://", StringComparison.OrdinalIgnoreCase)
                ? "hy2://" + raw.Substring("hysteria2://".Length)
                : raw;
            var uri = new Uri(norm);
            int port = uri.Port > 0 ? uri.Port : 443;
            var q = ParseQuery(uri.Query);
            string frag = OrDefault(UrlDecode(uri.Fragment.TrimStart('#')), "Hysteria2 · " + uri.Host);
            int up = 50, down = 200;
            int.TryParse(GetVal(q, "upmbps"), out up);
            int.TryParse(GetVal(q, "downmbps"), out down);

            return new VpnNode
            {
                Name = frag,
                CountryCode = InferCountryCode(frag, uri.Host),
                Host = uri.Host,
                Port = port,
                Protocol = ProtocolType.Hysteria2,
                Transport = TransportType.QUIC,
                Security = SecurityLayer.TLS,
                Credential = UrlDecode(uri.UserInfo),
                Sni = OrDefault(GetVal(q, "sni"), uri.Host),
                Alpn = "h3",
                ObfsType = GetVal(q, "obfs"),
                ObfsPassword = GetVal(q, "obfs-password"),
                UpMbps = up > 0 ? up : 50,
                DownMbps = down > 0 ? down : 200
            };
        }

        private static VpnNode ParseTuic(string raw)
        {
            var uri = new Uri(raw);
            int port = uri.Port > 0 ? uri.Port : 443;
            var q = ParseQuery(uri.Query);
            string frag = OrDefault(UrlDecode(uri.Fragment.TrimStart('#')), "TUIC · " + uri.Host);
            var up = UrlDecode(uri.UserInfo).Split(new[] { ':' }, 2);
            return new VpnNode
            {
                Name = frag,
                CountryCode = InferCountryCode(frag, uri.Host),
                Host = uri.Host,
                Port = port,
                Protocol = ProtocolType.TUIC,
                Transport = TransportType.QUIC,
                Security = SecurityLayer.TLS,
                Username = up[0],
                Credential = up.Length > 1 ? up[1] : "",
                Sni = OrDefault(GetVal(q, "sni"), uri.Host),
                Alpn = OrDefault(GetVal(q, "alpn"), "h3"),
                CongestionControl = OrDefault(GetVal(q, "congestion_control"), "bbr")
            };
        }

        private static VpnNode ParseWgUri(string raw)
        {
            var uri = new Uri(raw);
            int port = uri.Port > 0 ? uri.Port : 51820;
            var q = ParseQuery(uri.Query);
            string frag = OrDefault(UrlDecode(uri.Fragment.TrimStart('#')), "WireGuard · " + uri.Host);
            int? mtu = null;
            int m;
            if (int.TryParse(GetVal(q, "mtu"), out m) && m > 0) mtu = m;

            return new VpnNode
            {
                Name = frag,
                CountryCode = InferCountryCode(frag, uri.Host),
                Host = uri.Host,
                Port = port,
                Protocol = ProtocolType.WireGuard,
                Transport = TransportType.UDP,
                Security = SecurityLayer.WG_Noise,
                Credential = OrDefault(GetVal(q, "private_key"), UrlDecode(uri.UserInfo)),
                PublicKey = GetVal(q, "public_key"),
                PresharedKey = GetVal(q, "psk"),
                AllowedIps = OrDefault(GetVal(q, "allowed_ips"), "0.0.0.0/0, ::/0"),
                MtuOverride = mtu
            };
        }

        private static VpnNode ParseWireGuardIni(string ini)
        {
            string priv = "", pub = "", psk = "", endpoint = "", allowed = "0.0.0.0/0, ::/0";
            int? mtu = null;
            int ka = 25;
            foreach (var rawLine in ini.Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries))
            {
                var line = rawLine.Trim();
                if (line.StartsWith("#") || line.StartsWith("[")) continue;
                int eq = line.IndexOf('=');
                if (eq <= 0) continue;
                var k = line.Substring(0, eq).Trim().ToLowerInvariant();
                var v = line.Substring(eq + 1).Trim();
                if (k == "privatekey") priv = v;
                else if (k == "publickey") pub = v;
                else if (k == "presharedkey") psk = v;
                else if (k == "endpoint") endpoint = v;
                else if (k == "allowedips") allowed = v;
                else if (k == "mtu") { int m; if (int.TryParse(v, out m)) mtu = m; }
                else if (k == "persistentkeepalive") { int x; if (int.TryParse(v, out x)) ka = x; }
            }
            if (string.IsNullOrWhiteSpace(endpoint)) return null;
            int colon = endpoint.LastIndexOf(':');
            string host = colon > 0 ? endpoint.Substring(0, colon) : endpoint;
            int port = 51820;
            if (colon > 0) int.TryParse(endpoint.Substring(colon + 1), out port);

            return new VpnNode
            {
                Name = "WireGuard · " + host,
                CountryCode = InferCountryCode("", host),
                Host = host,
                Port = port > 0 ? port : 51820,
                Protocol = ProtocolType.WireGuard,
                Transport = TransportType.UDP,
                Security = SecurityLayer.WG_Noise,
                Credential = priv,
                PublicKey = pub,
                PresharedKey = psk,
                AllowedIps = allowed,
                MtuOverride = mtu,
                KeepaliveSec = ka
            };
        }

        private static VpnNode ParseSimpleAuthUri(string raw, ProtocolType protocol)
        {
            var norm = raw.StartsWith("socks://", StringComparison.OrdinalIgnoreCase)
                ? "socks5://" + raw.Substring("socks://".Length)
                : raw;
            var uri = new Uri(norm);
            int defPort = protocol == ProtocolType.SSH ? 22 : (protocol == ProtocolType.SOCKS5 ? 1080 : 8080);
            int port = uri.Port > 0 ? uri.Port : defPort;
            string frag = OrDefault(UrlDecode(uri.Fragment.TrimStart('#')), protocol + " · " + uri.Host);
            var up = UrlDecode(uri.UserInfo).Split(new[] { ':' }, 2);

            return new VpnNode
            {
                Name = frag,
                CountryCode = InferCountryCode(frag, uri.Host),
                Host = uri.Host,
                Port = port,
                Protocol = protocol,
                Transport = TransportType.TCP,
                Security = protocol == ProtocolType.SSH ? SecurityLayer.SSH_Key : SecurityLayer.None,
                Username = up[0],
                Credential = up.Length > 1 ? up[1] : ""
            };
        }

        public static string ExportToUri(VpnNode n)
        {
            var title = Uri.EscapeDataString(n.Name ?? n.Host);
            if (n.Protocol == ProtocolType.VLESS || n.Protocol == ProtocolType.Trojan)
            {
                string sec = n.Security == SecurityLayer.Reality ? "reality" : (n.Security == SecurityLayer.None ? "none" : "tls");
                return string.Format("{0}://{1}@{2}:{3}?type={4}&security={5}&sni={6}#{7}",
                    n.Protocol == ProtocolType.VLESS ? "vless" : "trojan",
                    n.Credential, n.Host, n.Port, n.Transport.ToString().ToLowerInvariant(), sec, n.Sni, title);
            }
            if (n.Protocol == ProtocolType.Hysteria2)
                return string.Format("hy2://{0}@{1}:{2}?sni={3}#{4}", n.Credential, n.Host, n.Port, n.Sni, title);
            if (n.Protocol == ProtocolType.TUIC)
                return string.Format("tuic://{0}:{1}@{2}:{3}?sni={4}#{5}", n.Username, n.Credential, n.Host, n.Port, n.Sni, title);
            return string.Format("{0}://{1}:{2}#{3}", n.Protocol.ToString().ToLowerInvariant(), n.Host, n.Port, title);
        }

        private static Dictionary<string, string> ParseQuery(string query)
        {
            var dict = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            if (string.IsNullOrWhiteSpace(query)) return dict;
            foreach (var pair in query.TrimStart('?').Split('&'))
            {
                int idx = pair.IndexOf('=');
                if (idx > 0) dict[UrlDecode(pair.Substring(0, idx))] = UrlDecode(pair.Substring(idx + 1));
            }
            return dict;
        }

        private static string GetVal(Dictionary<string, string> d, string k) { string v; return d.TryGetValue(k, out v) ? v : ""; }
        private static string GetObjStr(Dictionary<string, object> d, string k) { object v; return d.TryGetValue(k, out v) && v != null ? v.ToString() : ""; }
        private static string OrDefault(string s, string fallback) { return string.IsNullOrWhiteSpace(s) ? fallback : s; }
        private static string UrlDecode(string s) { return string.IsNullOrEmpty(s) ? "" : Uri.UnescapeDataString(s.Replace('+', ' ')); }

        public static string DecodeBase64Safe(string raw)
        {
            try
            {
                var c = raw.Trim().Replace('-', '+').Replace('_', '/');
                int mod = c.Length % 4;
                if (mod == 2) c += "==";
                else if (mod == 3) c += "=";
                return Encoding.UTF8.GetString(Convert.FromBase64String(c));
            }
            catch { return null; }
        }

        private static string InferCountryCode(string name, string host)
        {
            var text = (name + " " + host).ToLowerInvariant();
            if (text.Contains(".de") || text.Contains("fra") || text.Contains("герман") || text.Contains("франкф")) return "DE";
            if (text.Contains(".nl") || text.Contains("ams") || text.Contains("нидерл") || text.Contains("амстер")) return "NL";
            if (text.Contains(".fi") || text.Contains("hel") || text.Contains("финлянд") || text.Contains("хельсин")) return "FI";
            if (text.Contains(".pl") || text.Contains("waw") || text.Contains("польш") || text.Contains("варшав")) return "PL";
            if (text.Contains(".ee") || text.Contains("tll") || text.Contains("эстон")) return "EE";
            if (text.Contains(".us") || text.Contains("nyc") || text.Contains("сша")) return "US";
            if (text.Contains(".gb") || text.Contains(".uk") || text.Contains("lon")) return "GB";
            if (text.Contains(".sg") || text.Contains("sgp")) return "SG";
            if (text.Contains(".jp") || text.Contains("tyo")) return "JP";
            return "XX";
        }
    }

    public static class SubscriptionFetcher
    {
        public static async Task<SubscriptionFetchResult> FetchAsync(string rawUrl)
        {
            var url = (rawUrl ?? "").Trim();
            if (!url.StartsWith("http://", StringComparison.OrdinalIgnoreCase) &&
                !url.StartsWith("https://", StringComparison.OrdinalIgnoreCase))
            {
                return new SubscriptionFetchResult { Error = "URL должен начинаться с https:// или http://" };
            }

            try
            {
                ServicePointManager.SecurityProtocol = SecurityProtocolType.Tls12 | SecurityProtocolType.Tls11;
                var handler = new HttpClientHandler { UseProxy = false, AllowAutoRedirect = true };
                using (var client = new HttpClient(handler) { Timeout = TimeSpan.FromSeconds(15) })
                {
                    client.DefaultRequestHeaders.TryAddWithoutValidation("User-Agent", "ClientyYou/1.0 (Windows; sing-box)");
                    using (var resp = await client.GetAsync(url))
                    {
                        if (!resp.IsSuccessStatusCode)
                        {
                            return new SubscriptionFetchResult { Error = string.Format("HTTP {0}: {1}", (int)resp.StatusCode, resp.ReasonPhrase) };
                        }

                        var body = await resp.Content.ReadAsStringAsync();
                        var nodes = UriConfigParser.ParseBatch(body);
                        if (nodes.Count == 0)
                        {
                            return new SubscriptionFetchResult { Error = "Подписка загружена, но поддерживаемые узлы не найдены" };
                        }

                        string titleHeader = FirstHeader(resp, "Profile-Title") ?? FirstHeader(resp, "Subscription-Title");
                        string cdHeader = resp.Content.Headers.ContentDisposition != null ? resp.Content.Headers.ContentDisposition.FileName : null;
                        string userInfo = FirstHeader(resp, "Subscription-Userinfo");

                        string resolvedTitle = ParseTitle(titleHeader, cdHeader) ?? ParseBodyTitle(body) ?? new Uri(url).Host;
                        var ui = ParseUserInfo(userInfo);

                        long up, down, total, exp;
                        return new SubscriptionFetchResult
                        {
                            Nodes = nodes,
                            SuggestedName = resolvedTitle,
                            UploadBytes = ui.TryGetValue("upload", out up) ? (long?)up : null,
                            DownloadBytes = ui.TryGetValue("download", out down) ? (long?)down : null,
                            TotalBytes = ui.TryGetValue("total", out total) ? (long?)total : null,
                            ExpireEpochSec = ui.TryGetValue("expire", out exp) ? (long?)exp : null
                        };
                    }
                }
            }
            catch (Exception ex)
            {
                return new SubscriptionFetchResult { Error = ex.Message };
            }
        }

        private static string FirstHeader(HttpResponseMessage resp, string name)
        {
            IEnumerable<string> vals;
            if (resp.Headers.TryGetValues(name, out vals)) return vals.FirstOrDefault();
            return null;
        }

        private static Dictionary<string, long> ParseUserInfo(string raw)
        {
            var dict = new Dictionary<string, long>();
            if (string.IsNullOrWhiteSpace(raw)) return dict;
            foreach (var p in raw.Split(';'))
            {
                int eq = p.IndexOf('=');
                if (eq > 0)
                {
                    long val;
                    if (long.TryParse(p.Substring(eq + 1).Trim(), out val))
                        dict[p.Substring(0, eq).Trim().ToLowerInvariant()] = val;
                }
            }
            return dict;
        }

        private static string ParseTitle(string profileTitle, string contentDisposition)
        {
            if (!string.IsNullOrWhiteSpace(profileTitle))
            {
                var c = profileTitle.Trim();
                if (c.StartsWith("base64:", StringComparison.OrdinalIgnoreCase))
                {
                    var dec = UriConfigParser.DecodeBase64Safe(c.Substring(7).Trim());
                    if (!string.IsNullOrWhiteSpace(dec)) return dec.Trim();
                }
                return Uri.UnescapeDataString(c).Trim();
            }
            if (!string.IsNullOrWhiteSpace(contentDisposition))
            {
                return contentDisposition.Trim('"', ' ').Split('.')[0];
            }
            return null;
        }

        private static string ParseBodyTitle(string rawBody)
        {
            var text = rawBody.Contains("://") ? rawBody : (UriConfigParser.DecodeBase64Safe(rawBody) ?? rawBody);
            foreach (var rawLine in text.Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries).Take(12))
            {
                var line = rawLine.Trim();
                if (line.StartsWith("#profile-title:", StringComparison.OrdinalIgnoreCase) ||
                    line.StartsWith("//profile-title:", StringComparison.OrdinalIgnoreCase))
                {
                    var val = line.Substring(line.IndexOf(':') + 1).Trim();
                    if (val.StartsWith("base64:", StringComparison.OrdinalIgnoreCase))
                    {
                        var dec = UriConfigParser.DecodeBase64Safe(val.Substring(7).Trim());
                        if (!string.IsNullOrWhiteSpace(dec)) return dec.Trim();
                    }
                    if (!string.IsNullOrWhiteSpace(val)) return val;
                }
            }
            return null;
        }
    }
}

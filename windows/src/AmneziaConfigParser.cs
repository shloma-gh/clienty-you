using System;
using System.Collections;
using System.Collections.Generic;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Text;
using System.Text.RegularExpressions;
using System.Web.Script.Serialization;

namespace ClientyYou.Windows
{
    public static class AmneziaConfigParser
    {
        private const int MaxBytes = 2 * 1024 * 1024;
        private static readonly string[] InterfaceKeys = ("privatekey address dns mtu listenport jc jmin jmax s1 s2 s3 s4 h1 h2 h3 h4 i1 i2 i3 i4 i5 headerprotectionkey contentpaddingaddition rekeyaftertime rekeytimeout rejectaftertime keepalivetimeout maxhandshakeattempts randomtrailers disablecookies").Split(' ');
        private static readonly string[] PeerKeys = "publickey presharedkey endpoint allowedips persistentkeepalive".Split(' ');
        public static List<VpnNode> Parse(string raw)
        {
            try { return Extract(raw.Trim(), 0).GroupBy(n => n.WireGuardConfig).Select(g => g.First()).ToList(); }
            catch { return new List<VpnNode>(); }
        }

        private static List<VpnNode> Extract(string raw, int depth)
        {
            if (depth >= 12 || raw.Length > MaxBytes) throw new InvalidDataException("Слишком большой конфиг Amnezia");
            var scheme = new[] { "awg://", "amneziawg://", "wireguard://" }.FirstOrDefault(x => raw.StartsWith(x, StringComparison.OrdinalIgnoreCase));
            if (scheme != null) {
                var parts = raw.Substring(scheme.Length).Split(new[] { '#' }, 2);
                var name = parts.Length > 1 ? Uri.UnescapeDataString(parts[1]) : "";
                var nodes = DecodeConfig(parts[0], depth + 1);
                if (!string.IsNullOrWhiteSpace(name)) foreach (var node in nodes) node.Name = name;
                return nodes;
            }
            if (raw.StartsWith("vpn://", StringComparison.OrdinalIgnoreCase))
            {
                string b64 = raw.Substring(6).Trim().Replace('-', '+').Replace('_', '/');
                b64 = b64.PadRight((b64.Length + 3) / 4 * 4, '=');
                byte[] packed = Convert.FromBase64String(b64);
                if (packed.Length > 0 && packed[0] == (byte)'{') return Extract(Encoding.UTF8.GetString(packed), depth + 1);
                if (packed.Length > 0 && packed[0] == (byte)'[') return Extract(Encoding.UTF8.GetString(packed), depth + 1);
                if (packed.Length < 10 || packed.Length > MaxBytes) throw new InvalidDataException();
                long declared = ((long)packed[0] << 24) | ((long)packed[1] << 16) | ((long)packed[2] << 8) | packed[3];
                if (declared < 1 || declared > MaxBytes || (packed[4] & 15) != 8 || ((packed[4] << 8) + packed[5]) % 31 != 0 || (packed[5] & 32) != 0) throw new InvalidDataException();
                using (var input = new MemoryStream(packed, 6, packed.Length - 10))
                using (var inflate = new DeflateStream(input, CompressionMode.Decompress))
                using (var output = new MemoryStream())
                {
                    var buf = new byte[8192]; int n;
                    while ((n = inflate.Read(buf, 0, buf.Length)) > 0) {
                        if (output.Length + n > MaxBytes) throw new InvalidDataException();
                        output.Write(buf, 0, n);
                    }
                    var bytes = output.ToArray();
                    if (bytes.Length != declared) throw new InvalidDataException();
                    uint a = 1, b = 0;
                    foreach (byte value in bytes) { a = (a + value) % 65521; b = (b + a) % 65521; }
                    uint checksum = ((uint)packed[packed.Length - 4] << 24) | ((uint)packed[packed.Length - 3] << 16) | ((uint)packed[packed.Length - 2] << 8) | packed[packed.Length - 1];
                    if (((b << 16) | a) != checksum) throw new InvalidDataException();
                    return Extract(Encoding.UTF8.GetString(bytes), depth + 1);
                }
            }
            if (raw.StartsWith("{") || raw.StartsWith("[{") || raw.StartsWith("[\n{"))
                return Walk(new JavaScriptSerializer { MaxJsonLength = MaxBytes, RecursionLimit = 12 }.DeserializeObject(raw), depth + 1);
            if (raw.IndexOf("[Interface]", StringComparison.OrdinalIgnoreCase) >= 0)
                return new List<VpnNode> { ParseIni(raw) };
            if (raw.Length > 12 && Regex.IsMatch(raw, @"\A[A-Za-z0-9_+/=\r\n-]+\z")) return Extract("vpn://" + raw, depth + 1);
            return new List<VpnNode>();
        }

        private static List<VpnNode> DecodeConfig(string payload, int depth)
        {
            if (payload.Length > MaxBytes || depth >= 12) throw new InvalidDataException();
            var clean = Regex.Replace(payload, @"\s", "").Replace('-', '+').Replace('_', '/');
            clean = clean.PadRight((clean.Length + 3) / 4 * 4, '=');
            var decoded = Encoding.UTF8.GetString(Convert.FromBase64String(clean)).Trim();
            if (decoded.StartsWith("[") || decoded.StartsWith("{")) return Extract(decoded, depth + 1);
            return Extract("vpn://" + payload, depth + 1);
        }

        private static List<VpnNode> Walk(object value, int depth)
        {
            if (depth >= 12) throw new InvalidDataException();
            var result = new List<VpnNode>();
            var container = value as IDictionary<string, object>;
            if (container != null && container.ContainsKey("type") && container.ContainsKey("servers") &&
                new[] { "amneziawg", "awg", "wireguard", "wg" }.Contains(Convert.ToString(container["type"]).ToLowerInvariant())) {
                var servers = container["servers"] as IEnumerable;
                if (servers == null) return result;
                foreach (var item in servers) {
                    try {
                        var obj = item as IDictionary<string, object>;
                        var cfg = Convert.ToString(obj["config"]);
                        var name = obj.ContainsKey("name") ? Convert.ToString(obj["name"]) : "";
                        var nodes = cfg.TrimStart().StartsWith("[") ? Extract(cfg.Trim(), depth + 1) : DecodeConfig(cfg, depth + 1);
                        if (!string.IsNullOrWhiteSpace(name)) foreach (var node in nodes) node.Name = name;
                        result.AddRange(nodes);
                    } catch { }
                }
                return result;
            }
            var text = value as string;
            if (text != null) {
                text = text.Trim();
                if (new[] { "vpn://", "awg://", "amneziawg://", "wireguard://" }.Any(x => text.StartsWith(x, StringComparison.OrdinalIgnoreCase)) || text.StartsWith("{") || text.IndexOf("[Interface]", StringComparison.OrdinalIgnoreCase) >= 0)
                    result.AddRange(Extract(text, depth + 1));
            } else {
                var map = value as IDictionary<string, object>;
                if (map != null) foreach (var item in map.Values) result.AddRange(Walk(item, depth + 1));
                else if (value is IEnumerable) foreach (var item in (IEnumerable)value) result.AddRange(Walk(item, depth + 1));
            }
            return result;
        }

        public static VpnNode ParseIni(string raw)
        {
            var fields = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            var lines = new List<string>(); bool inInterface = false, inPeer = false, awg = false;
            foreach (var source in raw.Split('\n')) {
                var line = source.Split('#')[0].Trim();
                if (line.Length == 0) continue;
                if (line.Equals("[Interface]", StringComparison.OrdinalIgnoreCase) || line.Equals("[Device]", StringComparison.OrdinalIgnoreCase)) { inInterface = true; inPeer = false; }
                else if (line.Equals("[Peer]", StringComparison.OrdinalIgnoreCase)) { inInterface = false; inPeer = true; }
                else {
                    int eq = line.IndexOf('=');
                    if (eq < 1 || (!inInterface && !inPeer)) throw new InvalidDataException("Некорректный конфиг AmneziaWG");
                    var key = line.Substring(0, eq).Trim().ToLowerInvariant();
                    var val = line.Substring(eq + 1).Trim();
                    if (key == "headerprotectionkey" && Regex.IsMatch(val, @"\A[0-9a-fA-F]{64}\z")) {
                        var bytes = Enumerable.Range(0, 32).Select(i => Convert.ToByte(val.Substring(i * 2, 2), 16)).ToArray();
                        val = Convert.ToBase64String(bytes);
                        line = "HeaderProtectionKey = " + val;
                    }
                    if (!(inInterface ? InterfaceKeys : PeerKeys).Contains(key)) throw new InvalidDataException("Неподдерживаемый параметр: " + key);
                    if (inInterface && !new[] { "privatekey", "address", "dns", "mtu", "listenport" }.Contains(key)) awg = true;
                    if (key == "privatekey" || key == "publickey" || key == "presharedkey" || key == "headerprotectionkey")
                        if (Convert.FromBase64String(val).Length != 32) throw new InvalidDataException("Некорректный ключ");
                    fields[key] = val;
                }
                lines.Add(line);
            }
            if (!fields.ContainsKey("privatekey") || !fields.ContainsKey("address") || !fields.ContainsKey("publickey") || !fields.ContainsKey("endpoint") || !fields.ContainsKey("allowedips")) throw new InvalidDataException("Неполный конфиг AmneziaWG");
            var ep = new Uri("udp://" + fields["endpoint"]);
            if (ep.Port < 1 || ep.Port > 65535 || string.IsNullOrEmpty(ep.Host)) throw new InvalidDataException("Некорректный Endpoint");
            var host = ep.Host.Trim('[', ']');
            System.Net.IPAddress ip;
            if (System.Net.IPAddress.TryParse(host, out ip)) host = ip.ToString();
            return new VpnNode {
                Name = (awg ? "AmneziaWG" : "WireGuard") + " · " + host,
                Host = host, Port = ep.Port, Protocol = awg ? ProtocolType.AmneziaWG : ProtocolType.WireGuard,
                Transport = TransportType.UDP, Security = SecurityLayer.WG_Noise,
                Credential = fields["privatekey"], PublicKey = fields["publickey"], AllowedIps = fields["allowedips"],
                WireGuardConfig = string.Join("\n", lines), SubscriptionName = "Amnezia / WireGuard"
            };
        }
    }
}

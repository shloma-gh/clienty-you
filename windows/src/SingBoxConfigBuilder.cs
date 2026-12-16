using System;
using System.Collections.Generic;
using System.Linq;
using System.Web.Script.Serialization;

namespace ClientyYou.Windows
{
    public static class SingBoxConfigBuilder
    {
        private static readonly JavaScriptSerializer Json = new JavaScriptSerializer();

        public static string BuildJson(VpnNode node, WinSettings settings, IList<RoutingRule> resolvedRules = null)
        {
            if (!string.IsNullOrWhiteSpace(node.WireGuardConfig)) return node.WireGuardConfig;
            if (node.Protocol == ProtocolType.AmneziaWG) throw new InvalidOperationException("Для AmneziaWG импортируйте полный .conf или vpn:// профиль");
            var root = new Dictionary<string, object>
            {
                { "log", new Dictionary<string, object> { { "level", "info" }, { "timestamp", true } } },
                { "dns", BuildDns(settings) },
                { "inbounds", BuildInbounds(node, settings) },
                { "outbounds", BuildOutbounds(node, settings) },
                { "route", BuildRoute(node, settings, resolvedRules ?? settings.CustomRules) },
                { "experimental", new Dictionary<string, object>
                    {
                        { "cache_file", new Dictionary<string, object> { { "enabled", true }, { "path", System.IO.Path.Combine(StateStorage.DataDir, "sing-cache.db") } } },
                        { "clash_api", new Dictionary<string, object>
                            {
                                { "external_controller", "127.0.0.1:" + settings.ClashApiPort }
                            }
                        }
                    }
                }
            };
            return PrettyPrint(Json.Serialize(root));
        }

        private static Dictionary<string, object> BuildDns(WinSettings s)
        {
            string type = s.DnsMode == DnsMode.DoT ? "tls" : s.DnsMode == DnsMode.DoQ ? "quic" : s.DnsMode == DnsMode.UDP ? "udp" : "https";
            string raw = string.IsNullOrWhiteSpace(s.PrimaryDns) ? "dns.quad9.net" : s.PrimaryDns.Trim();
            Uri uri;
            if (!Uri.TryCreate(raw.Contains("://") ? raw : type + "://" + raw, UriKind.Absolute, out uri) || string.IsNullOrEmpty(uri.Host))
                throw new InvalidOperationException("Некорректный адрес основного DNS");
            var remote = new Dictionary<string, object> {
                { "tag", "dns-remote" }, { "type", type }, { "server", uri.Host.Trim('[', ']') }, { "detour", "proxy" }
            };
            if (uri.Port > 0) remote["server_port"] = uri.Port;
            if (type == "https") remote["path"] = uri.AbsolutePath == "/" ? "/dns-query" : uri.AbsolutePath;
            string directIp = string.IsNullOrWhiteSpace(s.FallbackDns) ? "1.1.1.1" : s.FallbackDns.Trim();
            var servers = new List<object> { remote, new Dictionary<string, object> {
                { "tag", "dns-direct" }, { "type", "udp" }, { "server", directIp }
            } };
            var dns = new Dictionary<string, object> {
                { "servers", servers }, { "final", "dns-remote" },
                { "strategy", s.Ipv6Enabled ? "prefer_ipv6" : "ipv4_only" }
            };
            if (s.WindowsConnectivityChecksDirect)
                dns["rules"] = new[] { new Dictionary<string, object> {
                    { "domain", WindowsProbeHosts }, { "action", "route" }, { "server", "dns-direct" }
                } };
            return dns;
        }

        private static readonly string[] WindowsProbeHosts = {
            "www.msftconnecttest.com", "ipv6.msftconnecttest.com", "dns.msftncsi.com", "www.msftncsi.com"
        };

        private static List<object> BuildInbounds(VpnNode node, WinSettings s)
        {
            var list = new List<object>();
            if (s.TunnelMode == WinTunnelMode.TunWintun)
            {
                var addrList = new List<string> { "172.19.0.1/30" };
                if (s.Ipv6Enabled) addrList.Add("fdfe:dcba:9876::1/126");
                list.Add(new Dictionary<string, object>
                {
                    { "type", "tun" },
                    { "tag", "tun-in" },
                    { "address", addrList },
                    { "mtu", node.MtuOverride ?? s.Mtu },
                    { "auto_route", true },
                    { "strict_route", s.StrictTunRoute },
                    { "stack", "gvisor" }
                });
            }

            list.Add(new Dictionary<string, object>
            {
                { "type", "mixed" },
                { "tag", "mixed-in" },
                { "listen", "127.0.0.1" },
                { "listen_port", s.MixedPort },
                { "set_system_proxy", false }
            });
            return list;
        }

        private static List<object> BuildOutbounds(VpnNode node, WinSettings s)
        {
            var proxy = new Dictionary<string, object>
            {
                { "tag", "proxy" },
                { "server", node.Host },
                { "server_port", node.Port }
            };

            switch (node.Protocol)
            {
                case ProtocolType.VLESS:
                    proxy["type"] = "vless";
                    proxy["uuid"] = node.Credential;
                    if (!string.IsNullOrWhiteSpace(node.Flow)) proxy["flow"] = node.Flow;
                    break;
                case ProtocolType.VMess:
                    proxy["type"] = "vmess";
                    proxy["uuid"] = node.Credential;
                    proxy["security"] = string.IsNullOrWhiteSpace(node.Cipher) ? "auto" : node.Cipher;
                    break;
                case ProtocolType.Trojan:
                    proxy["type"] = "trojan";
                    proxy["password"] = node.Credential;
                    break;
                case ProtocolType.Shadowsocks:
                    proxy["type"] = "shadowsocks";
                    proxy["method"] = node.Cipher;
                    proxy["password"] = node.Credential;
                    break;
                case ProtocolType.Hysteria2:
                    proxy["type"] = "hysteria2";
                    proxy["password"] = node.Credential;
                    proxy["up_mbps"] = node.UpMbps;
                    proxy["down_mbps"] = node.DownMbps;
                    if (!string.IsNullOrWhiteSpace(node.ObfsType))
                    {
                        proxy["obfs"] = new Dictionary<string, object>
                        {
                            { "type", node.ObfsType },
                            { "password", node.ObfsPassword }
                        };
                    }
                    break;
                case ProtocolType.TUIC:
                    proxy["type"] = "tuic";
                    proxy["uuid"] = node.Username;
                    proxy["password"] = node.Credential;
                    proxy["congestion_control"] = node.CongestionControl;
                    break;
                case ProtocolType.WireGuard:
                    proxy["type"] = "wireguard";
                    proxy["private_key"] = node.Credential;
                    proxy["peer_public_key"] = node.PublicKey;
                    if (!string.IsNullOrWhiteSpace(node.PresharedKey)) proxy["pre_shared_key"] = node.PresharedKey;
                    proxy["local_address"] = new[] { "172.16.0.2/32" };
                    proxy["mtu"] = node.MtuOverride ?? s.Mtu;
                    break;
                case ProtocolType.SSH:
                    proxy["type"] = "ssh";
                    proxy["user"] = node.Username;
                    proxy["password"] = node.Credential;
                    break;
                case ProtocolType.SOCKS5:
                    proxy["type"] = "socks";
                    proxy["version"] = "5";
                    if (!string.IsNullOrWhiteSpace(node.Username)) proxy["username"] = node.Username;
                    if (!string.IsNullOrWhiteSpace(node.Credential)) proxy["password"] = node.Credential;
                    break;
                case ProtocolType.HTTP:
                    proxy["type"] = "http";
                    if (!string.IsNullOrWhiteSpace(node.Username)) proxy["username"] = node.Username;
                    if (!string.IsNullOrWhiteSpace(node.Credential)) proxy["password"] = node.Credential;
                    break;
            }

            if (node.Security != SecurityLayer.None &&
                node.Protocol != ProtocolType.WireGuard &&
                node.Protocol != ProtocolType.Shadowsocks &&
                node.Protocol != ProtocolType.SSH)
            {
                var tls = new Dictionary<string, object>
                {
                    { "enabled", true },
                    { "server_name", string.IsNullOrWhiteSpace(node.Sni) ? node.Host : node.Sni }
                };
                if (!string.IsNullOrWhiteSpace(node.Alpn))
                {
                    tls["alpn"] = node.Alpn.Split(',').Select(x => x.Trim()).Where(x => x.Length > 0).ToArray();
                }
                if (!string.IsNullOrWhiteSpace(node.Fingerprint))
                {
                    tls["utls"] = new Dictionary<string, object> { { "enabled", true }, { "fingerprint", node.Fingerprint } };
                }
                if (node.Security == SecurityLayer.Reality)
                {
                    tls["reality"] = new Dictionary<string, object>
                    {
                        { "enabled", true },
                        { "public_key", node.PublicKey },
                        { "short_id", node.ShortId }
                    };
                }
                proxy["tls"] = tls;
            }

            if (node.Transport != TransportType.TCP && node.Transport != TransportType.UDP && node.Transport != TransportType.QUIC)
            {
                var tr = new Dictionary<string, object> { { "type", node.Transport.ToString().ToLowerInvariant() } };
                if (node.Transport == TransportType.GRPC) tr["service_name"] = string.IsNullOrWhiteSpace(node.ServiceName) ? "grpc" : node.ServiceName;
                else tr["path"] = string.IsNullOrWhiteSpace(node.Path) ? "/" : node.Path;
                proxy["transport"] = tr;
            }

            if (s.MuxEnabled && (node.Protocol == ProtocolType.VLESS || node.Protocol == ProtocolType.VMess || node.Protocol == ProtocolType.Trojan || node.Protocol == ProtocolType.Shadowsocks))
            {
                proxy["multiplex"] = new Dictionary<string, object>
                {
                    { "enabled", true },
                    { "protocol", s.MuxProtocol },
                    { "max_streams", s.MuxMaxStreams }
                };
            }

            return new List<object>
            {
                proxy,
                new Dictionary<string, object> { { "type", "direct" }, { "tag", "direct" } }
            };
        }

        private static Dictionary<string, object> BuildRoute(VpnNode node, WinSettings s, IList<RoutingRule> customRules)
        {
            var rules = new List<object>();
            var sets = new Dictionary<string, object>();
            if (s.SniffingEnabled) rules.Add(new Dictionary<string, object> { { "action", "sniff" } });
            rules.Add(new Dictionary<string, object> { { "protocol", "dns" }, { "action", "hijack-dns" } });
            if (s.WindowsConnectivityChecksDirect)
                rules.Add(new Dictionary<string, object> { { "domain", WindowsProbeHosts }, { "outbound", "direct" } });
            if (s.AllowLanBypass || s.RoutingMode == RoutingMode.BypassPrivateOnly || s.RoutingMode == RoutingMode.BypassLanAndRu)
                rules.Add(new Dictionary<string, object> { { "ip_is_private", true }, { "outbound", "direct" } });
            foreach (var r in (customRules ?? new List<RoutingRule>()).Where(x => x.Enabled))
            {
                var obj = new Dictionary<string, object>();
                string pattern = r.Pattern.Trim();
                switch (r.MatchType)
                {
                    case RuleMatchType.DomainSuffix: obj["domain_suffix"] = new[] { pattern.TrimStart('.') }; break;
                    case RuleMatchType.DomainExact: obj["domain"] = new[] { pattern }; break;
                    case RuleMatchType.DomainKeyword: obj["domain_keyword"] = new[] { pattern }; break;
                    case RuleMatchType.DomainRegex: obj["domain_regex"] = new[] { pattern }; break;
                    case RuleMatchType.IpCidr: obj["ip_cidr"] = new[] { pattern }; break;
                    case RuleMatchType.Port:
                        int port;
                        if (!int.TryParse(pattern, out port) || port < 1 || port > 65535) throw new InvalidOperationException("Некорректный порт: " + pattern);
                        obj["port"] = new[] { port }; break;
                    case RuleMatchType.Network:
                        if (pattern != "tcp" && pattern != "udp") throw new InvalidOperationException("Сеть должна быть tcp или udp");
                        obj["network"] = new[] { pattern }; break;
                    case RuleMatchType.GeoSite:
                    case RuleMatchType.GeoIp:
                        obj["rule_set"] = new[] { AddGeoSet(sets, r.MatchType == RuleMatchType.GeoSite, pattern) }; break;
                    default: throw new InvalidOperationException("Необработанный список правил");
                }
                if (r.Action == RuleAction.BLOCK) obj["action"] = "reject";
                else obj["outbound"] = r.Action == RuleAction.PROXY ? "proxy" : "direct";
                rules.Add(obj);
            }
            if (s.RoutingMode == RoutingMode.BypassLanAndRu)
                rules.Add(new Dictionary<string, object> { { "rule_set", new[] { AddGeoSet(sets, false, "ru") } }, { "outbound", "direct" } });
            var route = new Dictionary<string, object> {
                { "rules", rules }, { "auto_detect_interface", true }, { "default_domain_resolver", "dns-direct" },
                { "final", s.RoutingMode == RoutingMode.RuleBased ? "direct" : "proxy" }
            };
            if (sets.Count > 0) route["rule_set"] = sets.Values.ToList();
            return route;
        }

        private static string AddGeoSet(Dictionary<string, object> sets, bool site, string value)
        {
            string name = value.ToLowerInvariant();
            if (!System.Text.RegularExpressions.Regex.IsMatch(name, "^[a-z0-9][a-z0-9_-]{0,80}$"))
                throw new InvalidOperationException("Некорректный Geo-тег: " + value);
            string tag = (site ? "geosite-" : "geoip-") + name;
            if (!sets.ContainsKey(tag))
                sets[tag] = new Dictionary<string, object> {
                    { "type", "local" }, { "tag", tag }, { "format", "binary" },
                    { "path", RoutingLists.EnsureGeoSet(site, name) }
                };
            return tag;
        }

        public static string PrettyPrint(string json)
        {
            var sb = new System.Text.StringBuilder();
            int indent = 0;
            bool inString = false;
            for (int i = 0; i < json.Length; i++)
            {
                char ch = json[i];
                if (ch == '"' && (i == 0 || json[i - 1] != '\\')) inString = !inString;
                if (!inString)
                {
                    if (ch == '{' || ch == '[') { sb.Append(ch); sb.AppendLine(); indent++; sb.Append(' ', indent * 2); }
                    else if (ch == '}' || ch == ']') { sb.AppendLine(); indent--; sb.Append(' ', Math.Max(0, indent) * 2); sb.Append(ch); }
                    else if (ch == ',') { sb.Append(ch); sb.AppendLine(); sb.Append(' ', Math.Max(0, indent) * 2); }
                    else if (ch == ':') { sb.Append(": "); }
                    else if (!char.IsWhiteSpace(ch)) sb.Append(ch);
                }
                else sb.Append(ch);
            }
            return sb.ToString();
        }
    }
}

using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using System.Web.Script.Serialization;

namespace ClientyYou.Windows
{
    public enum ProtocolType
    {
        VLESS, VMess, Trojan, Shadowsocks, Hysteria2, TUIC, WireGuard, SSH, SOCKS5, HTTP, AmneziaWG
    }

    public enum TransportType
    {
        TCP, WS, GRPC, HTTPUpgrade, SplitHTTP, QUIC, UDP
    }

    public enum SecurityLayer
    {
        None, TLS, Reality, WG_Noise, SSH_Key
    }

    public enum WinTunnelMode
    {
        SystemProxy,
        TunWintun,
        LocalProxyOnly
    }

    public enum RoutingMode
    {
        Global,
        BypassLanAndRu,
        BypassPrivateOnly,
        RuleBased
    }

    public enum DnsMode
    {
        DoH, DoT, DoQ, UDP
    }

    public enum ThemeMode
    {
        System, Paper, Graphite
    }

    public enum AccentChoice
    {
        WindowsAccent, Terracotta, Forest, Cobalt
    }

    public enum GradientPreset
    {
        Signature, Dynamic, SageMint, CobaltMist, WarmPlum, None
    }

    public enum RuleAction { PROXY, DIRECT, BLOCK }
    public enum RuleMatchType { DomainSuffix, DomainExact, IpCidr, GeoSite, GeoIp, DomainKeyword, DomainRegex, Port, Network, List }

    public class RoutingRule
    {
        public string Id { get; set; }
        public RuleMatchType MatchType { get; set; }
        public string Pattern { get; set; }
        public RuleAction Action { get; set; }
        public bool Enabled { get; set; }
        public string Note { get; set; }

        public RoutingRule()
        {
            Id = Guid.NewGuid().ToString();
            MatchType = RuleMatchType.DomainSuffix;
            Pattern = "";
            Action = RuleAction.DIRECT;
            Enabled = true;
            Note = "";
        }
    }

    public class VpnNode
    {
        public string WireGuardConfig { get; set; }
        public string Id { get; set; }
        public string Name { get; set; }
        public string CountryCode { get; set; }
        public string Host { get; set; }
        public int Port { get; set; }
        public ProtocolType Protocol { get; set; }
        public TransportType Transport { get; set; }
        public SecurityLayer Security { get; set; }
        public string Credential { get; set; }
        public string Username { get; set; }
        public string Sni { get; set; }
        public string PublicKey { get; set; }
        public string ShortId { get; set; }
        public string Fingerprint { get; set; }
        public string Alpn { get; set; }
        public string Path { get; set; }
        public string ServiceName { get; set; }
        public string Flow { get; set; }
        public string CongestionControl { get; set; }
        public int UpMbps { get; set; }
        public int DownMbps { get; set; }
        public string ObfsType { get; set; }
        public string ObfsPassword { get; set; }
        public string Cipher { get; set; }
        public string AllowedIps { get; set; }
        public string PresharedKey { get; set; }
        public int KeepaliveSec { get; set; }
        public int? MtuOverride { get; set; }
        public string SubscriptionName { get; set; }
        public string SubscriptionId { get; set; }
        public int? LastLatencyMs { get; set; }
        public bool IsPinned { get; set; }

        public VpnNode()
        {
            Id = Guid.NewGuid().ToString();
            Name = "";
            CountryCode = "XX";
            Host = "";
            Port = 443;
            Protocol = ProtocolType.VLESS;
            Transport = TransportType.TCP;
            Security = SecurityLayer.TLS;
            Credential = "";
            Username = "";
            Sni = "";
            PublicKey = "";
            ShortId = "";
            Fingerprint = "chrome";
            Alpn = "h2,http/1.1";
            Path = "/";
            ServiceName = "";
            Flow = "";
            CongestionControl = "bbr";
            UpMbps = 50;
            DownMbps = 200;
            ObfsType = "";
            ObfsPassword = "";
            Cipher = "2022-blake3-aes-128-gcm";
            AllowedIps = "0.0.0.0/0, ::/0";
            PresharedKey = "";
            KeepaliveSec = 25;
            SubscriptionName = "Локальные профили";
        }
    }

    public class VpnSubscription
    {
        public string Id { get; set; }
        public string Name { get; set; }
        public string Url { get; set; }
        public long LastUpdatedEpochMs { get; set; }
        public int NodeCount { get; set; }
        public long? UploadBytes { get; set; }
        public long? DownloadBytes { get; set; }
        public long? TotalBytes { get; set; }
        public long? ExpireEpochSec { get; set; }
        public string LastError { get; set; }

        public VpnSubscription()
        {
            Id = Guid.NewGuid().ToString();
            Name = "Подписка";
            Url = "";
        }
    }

    public class WinSettings
    {
        public WinTunnelMode TunnelMode { get; set; }
        public bool MinimizeToTrayOnClose { get; set; }
        public bool StartWithWindows { get; set; }
        public bool AutoConnectOnLaunch { get; set; }
        public bool AutoUpdateSubscriptions { get; set; }
        public bool AutoUpdateApplication { get; set; }
        public int SubscriptionIntervalHours { get; set; }
        public int MixedPort { get; set; }
        public int ClashApiPort { get; set; }
        public int Mtu { get; set; }
        public bool StrictTunRoute { get; set; }
        public bool AllowLanBypass { get; set; }
        public bool SniffingEnabled { get; set; }
        public bool MuxEnabled { get; set; }
        public string MuxProtocol { get; set; }
        public int MuxMaxStreams { get; set; }
        public bool TlsFragmentEnabled { get; set; }
        public bool TcpFastOpen { get; set; }
        public bool Ipv6Enabled { get; set; }
        public bool WindowsConnectivityChecksDirect { get; set; }
        public DnsMode DnsMode { get; set; }
        public string PrimaryDns { get; set; }
        public string FallbackDns { get; set; }
        public bool FakeDnsEnabled { get; set; }
        public bool BlockAds { get; set; }
        public RoutingMode RoutingMode { get; set; }
        public ThemeMode ThemeMode { get; set; }
        public AccentChoice AccentChoice { get; set; }
        public GradientPreset GradientPreset { get; set; }
        public bool CompactNodeList { get; set; }
        public List<RoutingRule> CustomRules { get; set; }

        public WinSettings()
        {
            TunnelMode = WinTunnelMode.SystemProxy;
            MinimizeToTrayOnClose = true;
            AutoUpdateSubscriptions = true;
            AutoUpdateApplication = true;
            SubscriptionIntervalHours = 12;
            MixedPort = 10808;
            ClashApiPort = 19090;
            Mtu = 1400;
            AllowLanBypass = true;
            SniffingEnabled = true;
            MuxProtocol = "h2mux";
            MuxMaxStreams = 8;
            TcpFastOpen = true;
            WindowsConnectivityChecksDirect = true;
            DnsMode = DnsMode.DoH;
            PrimaryDns = "dns.quad9.net";
            FallbackDns = "1.1.1.1";
            RoutingMode = RoutingMode.BypassLanAndRu;
            ThemeMode = ThemeMode.System;
            AccentChoice = AccentChoice.WindowsAccent;
            GradientPreset = GradientPreset.Signature;
            CustomRules = CreateDefaultRules();
        }

        public static List<RoutingRule> CreateDefaultRules()
        {
            return new List<RoutingRule>
            {
                new RoutingRule { Id = "r1", MatchType = RuleMatchType.IpCidr, Pattern = "192.168.0.0/16", Action = RuleAction.DIRECT, Note = "Локальная сеть" },
                new RoutingRule { Id = "r2", MatchType = RuleMatchType.IpCidr, Pattern = "10.0.0.0/8", Action = RuleAction.DIRECT, Note = "Корпоративная сеть" },
                new RoutingRule { Id = "r3", MatchType = RuleMatchType.DomainSuffix, Pattern = ".ru", Action = RuleAction.DIRECT, Note = "Российские домены напрямую" }
            };
        }
    }

    public class AppStateData
    {
        public string SelectedNodeId { get; set; }
        public List<VpnNode> Nodes { get; set; }
        public List<VpnSubscription> Subscriptions { get; set; }
        public WinSettings Settings { get; set; }

        public AppStateData()
        {
            SelectedNodeId = "";
            Nodes = new List<VpnNode>();
            Subscriptions = new List<VpnSubscription>();
            Settings = new WinSettings();
        }
    }

    public static class StateStorage
    {
        private static readonly JavaScriptSerializer Serializer = new JavaScriptSerializer { MaxJsonLength = 32 * 1024 * 1024 };

        public static string DataDir
        {
            get
            {
                try
                {
                    var exeDir = AppDomain.CurrentDomain.BaseDirectory;
                    var portableDir = Path.Combine(exeDir, "ClientyYouData");
                    Directory.CreateDirectory(portableDir);
                    var probe = Path.Combine(portableDir, ".write_test");
                    File.WriteAllText(probe, "1");
                    File.Delete(probe);
                    return portableDir;
                }
                catch
                {
                    var dir = Path.Combine(
                        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                        "ClientyYou"
                    );
                    Directory.CreateDirectory(dir);
                    return dir;
                }
            }
        }

        public static string StatePath { get { return Path.Combine(DataDir, "state.json"); } }

        public static AppStateData Load()
        {
            try
            {
                if (!File.Exists(StatePath)) return new AppStateData();
                var json = File.ReadAllText(StatePath, new UTF8Encoding(false));
                var data = Serializer.Deserialize<AppStateData>(json);
                if (data == null) return new AppStateData();
                if (data.Nodes == null) data.Nodes = new List<VpnNode>();
                if (data.Subscriptions == null) data.Subscriptions = new List<VpnSubscription>();
                if (data.Settings == null) data.Settings = new WinSettings();
                if (data.Settings.CustomRules == null) data.Settings.CustomRules = WinSettings.CreateDefaultRules();
                return data;
            }
            catch
            {
                return new AppStateData();
            }
        }

        public static void Save(AppStateData state)
        {
            try
            {
                var json = Serializer.Serialize(state);
                File.WriteAllText(StatePath, json, new UTF8Encoding(false));
            }
            catch { }
        }
    }
}

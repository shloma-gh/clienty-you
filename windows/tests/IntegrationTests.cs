using System;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Runtime.InteropServices;
using ClientyYou.Windows;
using ProtocolType = ClientyYou.Windows.ProtocolType;

public static class IntegrationTests
{
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)] private static extern IntPtr LoadLibrary(string path);
    [DllImport("kernel32.dll", CharSet = CharSet.Ansi)] private static extern IntPtr GetProcAddress(IntPtr module, string name);
    [UnmanagedFunctionPointer(CallingConvention.Cdecl)] private delegate void GenerateKeypair(IntPtr publicKey, IntPtr privateKey);
    private static void Check(bool value, string message) { if (!value) throw new Exception(message); }
    public static void Main(string[] args)
    {
        var parsedRule = RoutingLists.Parse("geosite:google", RuleMatchType.DomainSuffix, RuleAction.PROXY);
        Check(parsedRule.MatchType == RuleMatchType.GeoSite && parsedRule.Pattern == "google", "GeoSite rule parsing");
        var listPath = Path.GetTempFileName();
        try {
            File.WriteAllText(listPath, "# comment\ndomain:example.org\ngeoip:ru\n192.168.0.0/16\n");
            var listRule = RoutingLists.Parse("list:(" + listPath + ")", RuleMatchType.DomainSuffix, RuleAction.BLOCK);
            var expanded = RoutingLists.Resolve(new[] { listRule });
            Check(expanded.Count == 3 && expanded.All(r => r.Action == RuleAction.BLOCK) && expanded[2].MatchType == RuleMatchType.IpCidr, "TXT list expansion");
        } finally { File.Delete(listPath); }
        var key = Convert.ToBase64String(Enumerable.Repeat((byte)1, 32).ToArray());
        var digest = new string('a', 64);
        var release = "{\"tag_name\":\"v99.0.0\",\"assets\":[{\"name\":\"ClientyYou.exe\",\"browser_download_url\":\"https://github.com/shloma-gh/clienty-you/releases/download/v99.0.0/ClientyYou.exe\",\"digest\":\"sha256:" + digest + "\",\"size\":1234}]}";
        var update = AppUpdater.ParseRelease(release);
        Check(update.Version == new Version(99, 0, 0) && update.Sha256 == digest, "Release metadata parsing failed");
        Check(AppUpdater.ParseRelease(release.Replace("99.0.0", "0.0.1")) == null, "Old release offered");
        bool rejected = false;
        try { AppUpdater.ParseRelease(release.Replace("github.com/shloma-gh", "example.com/shloma-gh")); }
        catch (InvalidDataException) { rejected = true; }
        Check(rejected, "Untrusted download accepted");
        var clean = DiagnosticLog.Clean("PrivateKey = " + key + " https://example.com/sub/secret 11111111-1111-1111-1111-111111111111");
        Check(!clean.Contains(key) && !clean.Contains("example.com") && !clean.Contains("11111111-1111"), "Diagnostic secrets leaked");
        var ringPath = Path.GetTempFileName();
        try {
            using (var writer = new BinaryWriter(File.Create(ringPath))) {
                writer.Write((uint)0x0badbabe); writer.Write((uint)2);
                for (int i = 0; i < 2048; i++) {
                    writer.Write(i < 2 ? (DateTime.UtcNow.Ticks - 621355968000000000L) * 100 : 0L);
                    var line = Encoding.UTF8.GetBytes(i == 0 ? "[TUN] [ClientyYouAWG] error " + key : "[TUN] [Other] private data");
                    writer.Write(line); writer.Write(new byte[512 - line.Length]);
                }
            }
            var lines = DiagnosticLog.ReadTunnelRing(ringPath, DateTime.UtcNow.AddMinutes(-1));
            Check(lines.Count == 1 && !lines[0].Contains(key), "Tunnel journal filtering failed");
        } finally { File.Delete(ringPath); }
        var conf = "[Interface]\nPrivateKey = " + key + "\nAddress = 10.8.0.2/32, fd00::2/128\nDNS = 1.1.1.1\nJc = 4\nS1 = 15\nS2 = 20\nS3 = 12\nS4 = 12\nH1 = 100-110\nH2 = 200-210\nH3 = 300-310\nH4 = 400-410\nI1 = <b 0xaabb><r 20>\nHeaderProtectionKey = " + key + "\nRandomTrailers = on\n[Peer]\nPublicKey = " + key + "\nEndpoint = [2001:db8::1]:51820\nAllowedIPs = 0.0.0.0/0, ::/0\n";
        var node = UriConfigParser.ParseBatch(conf).Single();
        var encoded = Convert.ToBase64String(Encoding.UTF8.GetBytes(conf)).TrimEnd('=').Replace('+', '-').Replace('/', '_');
        Check(UriConfigParser.ParseBatch("vpn://" + encoded).Single().Protocol == ProtocolType.AmneziaWG, "3x-ui plain config envelope");
        var mixed = UriConfigParser.ParseBatch("awg://" + encoded + "#Germany%20One\nvless://11111111-1111-1111-1111-111111111111@example.com:443#Other\namneziawg://" + encoded + "#France");
        Check(mixed.Count == 3 && mixed[0].Name == "Germany One" && mixed[2].Name == "France", "Mixed AWG links");
        var container = "{\"type\":\"amneziawg\",\"servers\":[{\"name\":\"Germany\",\"config\":\"" + encoded + "\"},{\"config\":\"invalid!\"}]}";
        Check(UriConfigParser.ParseBatch(container).Single().Name == "Germany", "AWG container");
        Check(AmneziaConfigParser.Parse("[Device]\nJc = 4\n" + conf.Replace("Jc = 4", "")).Single().Protocol == ProtocolType.AmneziaWG, "Device section");
        Check(node.Protocol == ProtocolType.AmneziaWG && node.Host == "2001:db8::1", "AWG / IPv6 import");
        Check(UriConfigParser.ExportToUri(node).Contains("H1 = 100-110"), "AWG parameters lost during export");
        Check(UriConfigParser.ParseBatch(conf.Replace("DNS = 1.1.1.1", "PostUp = arbitrary-command")).Count == 0, "Shell hook accepted");
        Check(UriConfigParser.ParseBatch(conf.Replace("Jc = 4", "UnknownObfuscation = 4")).Count == 0, "Unknown field silently ignored");
        if (args.Length > 0) {
            Check(UriConfigParser.ParseBatch(File.ReadAllText(args[0])).Count == 1, "qCompress nested Amnezia bundle");
            Check(UriConfigParser.ParseBatch(File.ReadAllText(args[0]).Substring(6)).Count == 1, "Bare Base64 qCompress bundle");
        }
        var id = DeviceIdentity.Hwid;
        Check(id == DeviceIdentity.Hwid && Regex.IsMatch(id, "^[a-zA-Z0-9=-]{10,64}$"), "Unstable or invalid HWID");
        FetchThroughMock("", "HTTP/1.1 200 OK", id, false).GetAwaiter().GetResult();
        FetchThroughMock("X-Hwid-Max-Devices-Reached: true\r\n", "HTTP/1.1 404 Not Found", id, true).GetAwaiter().GetResult();
        FetchThroughMock("X-Hwid-Blocked: true\r\n", "HTTP/1.1 404 Not Found", id, true).GetAwaiter().GetResult();
        if (args.Length > 1) {
            var nativeBytes = Encoding.ASCII.GetString(File.ReadAllBytes(args[1]));
            Check(nativeBytes.Contains("Binding v4 socket to interface") && nativeBytes.Contains("Monitoring default %s routes"),
                "Native AWG lacks upstream default-route socket binding");
            var module = LoadLibrary(Path.GetFullPath(args[1]));
            Check(module != IntPtr.Zero, "Cannot load AWG DLL");
            Check(GetProcAddress(module, "WireGuardTunnelService") != IntPtr.Zero, "Missing native tunnel entry point");
            var address = GetProcAddress(module, "WireGuardGenerateKeypair");
            Check(address != IntPtr.Zero, "Missing native keypair entry point");
            var generate = (GenerateKeypair)Marshal.GetDelegateForFunctionPointer(address, typeof(GenerateKeypair));
            var pub = Marshal.AllocHGlobal(32); var priv = Marshal.AllocHGlobal(32);
            try {
                generate(pub, priv); var bytes = new byte[32]; Marshal.Copy(pub, bytes, 0, 32);
                Check(bytes.Any(b => b != 0), "Native AWG keypair generation failed");
            } finally { Marshal.FreeHGlobal(pub); Marshal.FreeHGlobal(priv); }
            Console.WriteLine("PASS: native AmneziaWG ABI and keypair generation");
        }
        Console.WriteLine("PASS: AWG import/export, IPv6, qCompress, hook rejection, stable HWID, HTTP header contract and server denials");
    }

    private static async Task FetchThroughMock(string headers, string status, string id, bool denied)
    {
        var listener = new TcpListener(IPAddress.Loopback, 0); listener.Start();
        var port = ((IPEndPoint)listener.LocalEndpoint).Port;
        var server = Task.Run(async () => {
            using (var socket = await listener.AcceptTcpClientAsync())
            using (var stream = socket.GetStream())
            using (var reader = new StreamReader(stream, Encoding.ASCII, false, 1024, true)) {
                var request = new StringBuilder(); string line;
                while (!string.IsNullOrEmpty(line = await reader.ReadLineAsync())) request.AppendLine(line);
                Check(request.ToString().IndexOf("x-hwid: " + id, StringComparison.OrdinalIgnoreCase) >= 0, "Missing HWID request header");
                Check(request.ToString().IndexOf("x-device-os: Windows", StringComparison.OrdinalIgnoreCase) >= 0, "Missing OS metadata");
                var body = "vless://11111111-1111-1111-1111-111111111111@example.com:443?security=tls#Test";
                var bytes = Encoding.ASCII.GetBytes(status + "\r\n" + headers + "Content-Length: " + body.Length + "\r\nConnection: close\r\n\r\n" + body);
                await stream.WriteAsync(bytes, 0, bytes.Length);
            }
        });
        try {
            var result = await SubscriptionFetcher.FetchAsync("http://127.0.0.1:" + port + "/subscription");
            await server;
            Check(denied ? !string.IsNullOrEmpty(result.Error) && result.Nodes.Count == 0 : result.Nodes.Count == 1 && string.IsNullOrEmpty(result.Error), "Incorrect subscription result");
        } finally { listener.Stop(); }
    }
}

using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Reflection;
using System.Net.Http;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using Microsoft.Win32;

namespace ClientyYou.Windows
{
    public class LogEntry
    {
        public string Timestamp { get; set; }
        public string Level { get; set; }
        public string Tag { get; set; }
        public string Message { get; set; }
    }

    public class CoreManager
    {
        [DllImport("wininet.dll")]
        private static extern bool InternetSetOption(IntPtr hInternet, int dwOption, IntPtr lpBuffer, int dwBufferLength);

        private const int INTERNET_OPTION_SETTINGS_CHANGED = 39;
        private const int INTERNET_OPTION_REFRESH = 37;
        private const string InternetSettingsKey = @"Software\Microsoft\Windows\CurrentVersion\Internet Settings";
        private const string RunKey = @"Software\Microsoft\Windows\CurrentVersion\Run";

        private Process _process;
        private AmneziaService _amnezia;
        private CancellationTokenSource _trafficCts;
        private bool _proxyApplied;
        private int _prevProxyEnable;
        private string _prevProxyServer;
        private string _prevProxyOverride;

        public bool IsRunning { get { return (_amnezia != null && _amnezia.IsRunning) || (_process != null && !_process.HasExited); } }
        public DateTime? ConnectedSince { get; private set; }
        public long RxTotalBytes { get; private set; }
        public long TxTotalBytes { get; private set; }
        public long RxPerSec { get; private set; }
        public long TxPerSec { get; private set; }
        public string LastError { get; private set; }

        public event Action StateChanged;
        public event Action<LogEntry> LogAdded;
        public event Action TrafficUpdated;

        private readonly List<LogEntry> _logs = new List<LogEntry>();
        public CoreManager()
        {
            foreach (var line in DiagnosticLog.ReadRecent().Split(new[] { '\n' }, StringSplitOptions.RemoveEmptyEntries)) {
                int start = line.IndexOf(" [", StringComparison.Ordinal), end = line.IndexOf("] ", StringComparison.Ordinal);
                if (start < 0 || end <= start) continue;
                var meta = line.Substring(start + 2, end - start - 2).Split('/');
                if (meta.Length != 2) continue;
                _logs.Add(new LogEntry { Timestamp = line.Substring(0, start), Level = meta[0], Tag = meta[1], Message = DiagnosticLog.Clean(line.Substring(end + 2).TrimEnd('\r')) });
            }
            if (_logs.Count > 400) _logs.RemoveRange(0, _logs.Count - 400);
        }
        public List<LogEntry> GetLogsSnapshot()
        {
            lock (_logs) return new List<LogEntry>(_logs);
        }

        public void ClearLogs()
        {
            DiagnosticLog.Clear();
            lock (_logs) _logs.Clear();
            AppendLog("INFO", "CORE", "Журнал очищен");
        }

        private void CollectAwgDiagnostics()
        {
            foreach (var line in AmneziaService.ReadDiagnostics().Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries))
                AppendLog("INFO", "AWG-DETAIL", line);
        }

        public string BuildDiagnosticReport()
        {
            var report = new StringBuilder();
            report.AppendLine("Clienty You — Windows diagnostics");
            report.AppendLine("Time: " + DateTimeOffset.Now.ToString("o"));
            report.AppendLine("OS: " + Environment.OSVersion.VersionString);
            report.AppendLine("64-bit process: " + Environment.Is64BitProcess + "; Administrator: " + IsAdministrator());
            try
            {
                var type = Type.GetTypeFromCLSID(new Guid("DCB00C01-570F-4A9B-8D69-199FDBA5723B"));
                object manager = Activator.CreateInstance(type);
                try
                {
                    object connected = type.InvokeMember("IsConnectedToInternet", BindingFlags.GetProperty, null, manager, null);
                    report.AppendLine("Windows NCSI Internet: " + connected);
                }
                finally { if (Marshal.IsComObject(manager)) Marshal.ReleaseComObject(manager); }
            }
            catch (Exception ex) { report.AppendLine("Windows NCSI status unavailable: " + DiagnosticLog.Clean(ex.GetBaseException().Message)); }
            if (_amnezia != null && _amnezia.IsRunning) {
                try { var stats = _amnezia.Totals(); report.AppendLine("AWG: rx=" + stats[0] + ", tx=" + stats[1] + ", last handshake Unix=" + stats[2]); }
                catch (Exception ex) { report.AppendLine("AWG statistics error: " + DiagnosticLog.Clean(ex.GetBaseException().Message)); }
            }
            report.AppendLine("--- Application log ---");
            report.Append(DiagnosticLog.ReadRecent());
            report.AppendLine("--- AmneziaWG service and core ---");
            report.Append(AmneziaService.ReadDiagnostics());
            return report.ToString();
        }

        public void AppendLog(string level, string tag, string msg)
        {
            var entry = new LogEntry
            {
                Timestamp = DateTime.Now.ToString("HH:mm:ss"),
                Level = level,
                Tag = tag,
                Message = DiagnosticLog.Clean(msg)
            };
            DiagnosticLog.Write(level, tag, entry.Message);
            lock (_logs)
            {
                _logs.Add(entry);
                if (_logs.Count > 400) _logs.RemoveAt(0);
            }
            var handler = LogAdded;
            if (handler != null) handler(entry);
        }

        public static string CoreDir
        {
            get
            {
                var exeDir = AppDomain.CurrentDomain.BaseDirectory;
                var adjacent = Path.Combine(exeDir, "core");
                if (File.Exists(Path.Combine(adjacent, "sing-box.exe")) && File.Exists(Path.Combine(adjacent, "tunnel.dll")) && File.Exists(Path.Combine(adjacent, "wintun.dll"))) return adjacent;

                var extracted = Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    "ClientyYou", "core-1.14.8-awg-1.2.0"
                );
                Directory.CreateDirectory(extracted);
                ExtractEmbeddedGzip("sing-box.exe.gz", Path.Combine(extracted, "sing-box.exe"));
                ExtractEmbeddedGzip("wintun.dll.gz", Path.Combine(extracted, "wintun.dll"));
                ExtractEmbeddedGzip("tunnel.dll.gz", Path.Combine(extracted, "tunnel.dll"));
                return extracted;
            }
        }

        private static void ExtractEmbeddedGzip(string resourceName, string targetPath)
        {
            try
            {
                if (File.Exists(targetPath) && new FileInfo(targetPath).Length > 10000) return;
                var asm = Assembly.GetExecutingAssembly();
                using (var stream = asm.GetManifestResourceStream(resourceName))
                {
                    if (stream == null) return;
                    using (var gz = new GZipStream(stream, CompressionMode.Decompress))
                    using (var fs = new FileStream(targetPath, FileMode.Create, FileAccess.Write, FileShare.None))
                    {
                        gz.CopyTo(fs);
                    }
                }
            }
            catch { }
        }

        public static bool IsAdministrator()
        {
            try
            {
                var id = WindowsIdentity.GetCurrent();
                var principal = new WindowsPrincipal(id);
                return principal.IsInRole(WindowsBuiltInRole.Administrator);
            }
            catch { return false; }
        }

        public bool Start(VpnNode node, WinSettings settings)
        {
            Stop();
            if (IsRunning) { LastError = "Не удалось остановить предыдущий туннель"; return false; }
            LastError = null;
            RxTotalBytes = 0;
            TxTotalBytes = 0;
            RxPerSec = 0;
            TxPerSec = 0;

            if (node.Protocol == ProtocolType.AmneziaWG || !string.IsNullOrWhiteSpace(node.WireGuardConfig)) {
                try {
                    AppendLog("INFO", "AWG", "Начало подключения AmneziaWG");
                    _amnezia = new AmneziaService();
                    _amnezia.Start(node);
                    ConnectedSince = DateTime.Now;
                    AppendLog("INFO", "AWG", "Ядро AmneziaWG запущено: системный TUN, DNS и AllowedIPs из профиля");
                    var engine = _amnezia;
                    _trafficCts = new CancellationTokenSource();
                    var token = _trafficCts.Token;
                    Task.Run(async () => {
                        var started = Stopwatch.StartNew();
                        bool handshakeSeen = false, warned = false, statsFailed = false;
                        while (!token.IsCancellationRequested) {
                            await Task.Delay(1000, token);
                            if (!engine.CheckRunning()) {
                                LastError = "Служба AmneziaWG остановлена. Проверьте конфигурацию и журнал событий Windows.";
                                AppendLog("WARN", "AWG", LastError);
                                CollectAwgDiagnostics();
                                try { engine.Stop(); } catch { }
                                if (_amnezia == engine) _amnezia = null;
                                CleanupAfterExit(); break;
                            }
                            try {
                                var totals = engine.Totals();
                                RxPerSec = Math.Max(0, totals[0] - RxTotalBytes); TxPerSec = Math.Max(0, totals[1] - TxTotalBytes);
                                RxTotalBytes = totals[0]; TxTotalBytes = totals[1];
                                statsFailed = false;
                                if (totals[2] > 0 && !handshakeSeen) {
                                    handshakeSeen = true;
                                    AppendLog("INFO", "AWG", "Подтверждён обмен с сервером (handshake); RX=" + totals[0] + ", TX=" + totals[1]);
                                }
                                if (!handshakeSeen && !warned && started.Elapsed.TotalSeconds >= 15) {
                                    warned = true;
                                    AppendLog("WARN", "AWG", "За 15 секунд handshake не подтверждён. RX=" + totals[0] + ", TX=" + totals[1] + ". Проверьте доступность UDP-сервера и ключи профиля; попробуйте открыть сайт.");
                                    CollectAwgDiagnostics();
                                }
                                var updated = TrafficUpdated; if (updated != null) updated();
                            } catch (Exception ex) {
                                if (!statsFailed) {
                                    AppendLog("WARN", "AWG", "Не удалось прочитать статистику туннеля: " + ex.GetBaseException().Message);
                                    CollectAwgDiagnostics();
                                }
                                statsFailed = true;
                            }
                        }
                    }, token);
                    NotifyStateChanged();
                    return true;
                } catch (Exception ex) {
                    LastError = ex.Message;
                    AppendLog("WARN", "AWG", ex.Message);
                    CollectAwgDiagnostics();
                    if (_amnezia != null) { try { _amnezia.Stop(); } catch { } _amnezia = null; }
                    NotifyStateChanged(); return false;
                }
            }

            var sbExe = Path.Combine(CoreDir, "sing-box.exe");
            if (!File.Exists(sbExe))
            {
                LastError = "Не найден core\\sing-box.exe";
                AppendLog("WARN", "CORE", LastError);
                NotifyStateChanged();
                return false;
            }

            if (settings.TunnelMode == WinTunnelMode.TunWintun && !IsAdministrator())
            {
                LastError = "Режим TUN (Wintun) требует запуска от имени администратора";
                AppendLog("WARN", "TUN", LastError);
                NotifyStateChanged();
                return false;
            }

            string cfgJson;
            try
            {
                var rules = RoutingLists.Resolve(settings.CustomRules);
                cfgJson = SingBoxConfigBuilder.BuildJson(node, settings, rules);
            }
            catch (Exception ex)
            {
                LastError = "Ошибка правил или DNS: " + ex.GetBaseException().Message;
                AppendLog("WARN", "ROUTE", LastError);
                NotifyStateChanged();
                return false;
            }
            var cfgPath = Path.Combine(StateStorage.DataDir, "active_config.json");
            File.WriteAllText(cfgPath, cfgJson, new UTF8Encoding(false));

            AppendLog("INFO", "CORE", string.Format("Запуск {0} ({1}:{2}), режим={3}", node.Protocol, node.Host, node.Port, settings.TunnelMode));

            var psi = new ProcessStartInfo
            {
                FileName = sbExe,
                Arguments = string.Format("run -c \"{0}\"", cfgPath),
                WorkingDirectory = CoreDir,
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true
            };

            try
            {
                var proc = new Process { StartInfo = psi, EnableRaisingEvents = true };
                proc.OutputDataReceived += (s, e) => { if (!string.IsNullOrWhiteSpace(e.Data)) AppendLog("INFO", "SING", e.Data); };
                proc.ErrorDataReceived += (s, e) => { if (!string.IsNullOrWhiteSpace(e.Data)) AppendLog("INFO", "SING", e.Data); };
                proc.Exited += (s, e) =>
                {
                    if (_process == proc)
                    {
                        if (proc.ExitCode != 0) LastError = "sing-box завершился с кодом " + proc.ExitCode;
                        CleanupAfterExit();
                    }
                };

                proc.Start();
                proc.BeginOutputReadLine();
                proc.BeginErrorReadLine();
                _process = proc;
                ConnectedSince = DateTime.Now;

                if (settings.TunnelMode == WinTunnelMode.SystemProxy)
                {
                    ApplySystemProxy("127.0.0.1:" + settings.MixedPort, settings.WindowsConnectivityChecksDirect);
                }

                StartTrafficMonitor(settings.ClashApiPort);
                NotifyStateChanged();
                return true;
            }
            catch (Exception ex)
            {
                LastError = ex.Message;
                AppendLog("WARN", "CORE", "Ошибка запуска: " + ex.Message);
                Stop();
                return false;
            }
        }

        public void Stop()
        {
            LastError = null;
            if (_amnezia != null) {
                try { _amnezia.Stop(); _amnezia = null; }
                catch (Exception ex) { LastError = ex.Message; AppendLog("WARN", "AWG", "Не удалось остановить туннель: " + ex.Message); NotifyStateChanged(); return; }
            }
            if (_trafficCts != null)
            {
                _trafficCts.Cancel();
                _trafficCts = null;
            }

            var proc = _process;
            _process = null;
            if (proc != null)
            {
                try
                {
                    if (!proc.HasExited)
                    {
                        proc.Kill();
                        proc.WaitForExit(1500);
                    }
                }
                catch { }
                proc.Dispose();
            }
            CleanupAfterExit();
        }

        private void CleanupAfterExit()
        {
            _process = null;
            ConnectedSince = null;
            RxPerSec = 0;
            TxPerSec = 0;
            RestoreSystemProxy();
            NotifyStateChanged();
        }

        private void ApplySystemProxy(string proxyServer, bool directWindowsChecks)
        {
            try
            {
                using (var key = Registry.CurrentUser.OpenSubKey(InternetSettingsKey, true))
                {
                    if (key == null) return;
                    _prevProxyEnable = Convert.ToInt32(key.GetValue("ProxyEnable", 0));
                    _prevProxyServer = key.GetValue("ProxyServer", "") as string ?? "";
                    _prevProxyOverride = key.GetValue("ProxyOverride", "") as string ?? "";

                    key.SetValue("ProxyEnable", 1, RegistryValueKind.DWord);
                    key.SetValue("ProxyServer", proxyServer, RegistryValueKind.String);
                    string bypass = "localhost;127.*;10.*;172.16.*;192.168.*;<local>";
                    if (directWindowsChecks) bypass += ";www.msftconnecttest.com;ipv6.msftconnecttest.com;dns.msftncsi.com;www.msftncsi.com";
                    key.SetValue("ProxyOverride", bypass, RegistryValueKind.String);
                    _proxyApplied = true;
                }
                InternetSetOption(IntPtr.Zero, INTERNET_OPTION_SETTINGS_CHANGED, IntPtr.Zero, 0);
                InternetSetOption(IntPtr.Zero, INTERNET_OPTION_REFRESH, IntPtr.Zero, 0);
                AppendLog("INFO", "PROXY", "Системный прокси Windows включен: " + proxyServer);
            }
            catch (Exception ex)
            {
                AppendLog("WARN", "PROXY", "Не удалось включить системный прокси: " + ex.Message);
            }
        }

        public void RestoreSystemProxy()
        {
            if (!_proxyApplied) return;
            _proxyApplied = false;
            try
            {
                using (var key = Registry.CurrentUser.OpenSubKey(InternetSettingsKey, true))
                {
                    if (key == null) return;
                    key.SetValue("ProxyEnable", _prevProxyEnable, RegistryValueKind.DWord);
                    if (!string.IsNullOrEmpty(_prevProxyServer)) key.SetValue("ProxyServer", _prevProxyServer, RegistryValueKind.String);
                    else key.DeleteValue("ProxyServer", false);
                    if (!string.IsNullOrEmpty(_prevProxyOverride)) key.SetValue("ProxyOverride", _prevProxyOverride, RegistryValueKind.String);
                }
                InternetSetOption(IntPtr.Zero, INTERNET_OPTION_SETTINGS_CHANGED, IntPtr.Zero, 0);
                InternetSetOption(IntPtr.Zero, INTERNET_OPTION_REFRESH, IntPtr.Zero, 0);
                AppendLog("INFO", "PROXY", "Системный прокси Windows восстановлен");
            }
            catch { }
        }

        private void StartTrafficMonitor(int clashPort)
        {
            var cts = new CancellationTokenSource();
            _trafficCts = cts;
            var json = new JavaScriptSerializer();

            Task.Run(async () =>
            {
                await Task.Delay(700, cts.Token).ConfigureAwait(false);
                while (!cts.IsCancellationRequested && IsRunning)
                {
                    bool hadError = false;
                    try
                    {
                        var handler = new HttpClientHandler { UseProxy = false };
                        using (var client = new HttpClient(handler) { Timeout = Timeout.InfiniteTimeSpan })
                        using (var stream = await client.GetStreamAsync("http://127.0.0.1:" + clashPort + "/traffic").ConfigureAwait(false))
                        using (var reader = new StreamReader(stream))
                        {
                            while (!cts.IsCancellationRequested && !reader.EndOfStream)
                            {
                                var line = await reader.ReadLineAsync().ConfigureAwait(false);
                                if (string.IsNullOrWhiteSpace(line)) continue;
                                var obj = json.Deserialize<Dictionary<string, object>>(line);
                                if (obj != null)
                                {
                                    long up = obj.ContainsKey("up") ? Convert.ToInt64(obj["up"]) : 0;
                                    long down = obj.ContainsKey("down") ? Convert.ToInt64(obj["down"]) : 0;
                                    TxPerSec = up;
                                    RxPerSec = down;
                                    TxTotalBytes += up;
                                    RxTotalBytes += down;
                                    var th = TrafficUpdated;
                                    if (th != null) th();
                                }
                            }
                        }
                    }
                    catch
                    {
                        hadError = true;
                    }
                    if (hadError && !cts.IsCancellationRequested)
                        await Task.Delay(1000, cts.Token).ConfigureAwait(false);
                }
            }, cts.Token);
        }

        public static async Task<int?> MeasureTcpLatencyAsync(string host, int port, int timeoutMs = 2500)
        {
            try
            {
                var sw = Stopwatch.StartNew();
                using (var client = new TcpClient())
                {
                    var connectTask = client.ConnectAsync(host, port);
                    var done = await Task.WhenAny(connectTask, Task.Delay(timeoutMs)).ConfigureAwait(false);
                    if (done != connectTask || !client.Connected) return null;
                }
                sw.Stop();
                return Math.Max(1, (int)sw.ElapsedMilliseconds);
            }
            catch { return null; }
        }

        public static void SetStartWithWindows(bool enabled)
        {
            try
            {
                using (var key = Registry.CurrentUser.OpenSubKey(RunKey, true))
                {
                    if (key == null) return;
                    if (enabled)
                    {
                        var exe = Process.GetCurrentProcess().MainModule.FileName;
                        key.SetValue("ClientyYou", "\"" + exe + "\" --minimized", RegistryValueKind.String);
                    }
                    else
                    {
                        key.DeleteValue("ClientyYou", false);
                    }
                }
            }
            catch { }
        }

        private void NotifyStateChanged()
        {
            var h = StateChanged;
            if (h != null) h();
        }
    }
}

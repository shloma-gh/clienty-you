using System;
using System.Diagnostics;
using System.IO;
using System.IO.Pipes;
using System.Runtime.InteropServices;
using System.Security.AccessControl;
using System.Security.Principal;
using System.ServiceProcess;
using System.Text;
using System.IO.Compression;
using System.Threading;

namespace ClientyYou.Windows
{
    public sealed class AmneziaService
    {
        private const string Name = "ClientyYouAWG";
        private volatile bool _started;
        public bool IsRunning { get { return _started; } }
        public bool CheckRunning() {
            if (!_started) return false;
            try { using (var service = new ServiceController(Name)) return service.Status == ServiceControllerStatus.Running; }
            catch { return false; }
        }

        public void Start(VpnNode node)
        {
            if (!CoreManager.IsAdministrator()) throw new InvalidOperationException("AmneziaWG требует запуска от имени администратора (системный TUN)");
            AmneziaConfigParser.ParseIni(node.WireGuardConfig); // Reject shell hooks before writing any privileged config.
            // LocalSystem must never execute code from Downloads or a user-writable cache.
            var dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "ClientyYou", "AWG-1.2.3");
            var security = new DirectorySecurity();
            security.SetAccessRuleProtection(true, false);
            foreach (var sid in new[] { new SecurityIdentifier(WellKnownSidType.LocalSystemSid, null), new SecurityIdentifier(WellKnownSidType.BuiltinAdministratorsSid, null) })
                security.AddAccessRule(new FileSystemAccessRule(sid, FileSystemRights.FullControl, InheritanceFlags.ContainerInherit | InheritanceFlags.ObjectInherit, PropagationFlags.None, AccessControlType.Allow));
            Directory.CreateDirectory(dir, security);
            if ((File.GetAttributes(dir) & FileAttributes.ReparsePoint) != 0)
                throw new IOException("Каталог службы не должен быть ссылкой");
            Directory.SetAccessControl(dir, security);
            bool exists;
            using (var service = new ServiceController(Name)) {
                try {
                    var status = service.Status; exists = true;
                    if (status != ServiceControllerStatus.Stopped) { service.Stop(); WaitForState(service, ServiceControllerStatus.Stopped, 20); }
                } catch (InvalidOperationException) { exists = false; }
            }
            var configPath = Path.Combine(dir, "ClientyYouAWG.conf");
            File.WriteAllText(configPath, node.WireGuardConfig, new UTF8Encoding(false));
            var serviceExe = Path.Combine(dir, "ClientyYouService.exe");
            var currentExe = Process.GetCurrentProcess().MainModule.FileName;
            if (!string.Equals(currentExe, serviceExe, StringComparison.OrdinalIgnoreCase))
                File.Copy(currentExe, serviceExe, true);
            ExtractServiceResource("tunnel.dll.gz", Path.Combine(dir, "tunnel.dll"));
            ExtractServiceResource("wintun.dll.gz", Path.Combine(dir, "wintun.dll"));
            var command = "\"" + serviceExe + "\" --awg-service \"" + configPath + "\" \"" + dir + "\"";
            RunSc((exists ? "config " : "create ") + Name + " binPath= \"" + command.Replace("\"", "\\\"") + "\" start= demand depend= Nsi");
            // The upstream WFP rules require the service SID in the process token.
            RunSc("sidtype " + Name + " unrestricted");
            _started = true;
            try {
                using (var service = new ServiceController(Name)) { service.Start(); WaitForState(service, ServiceControllerStatus.Running, 25); }
            } catch { try { Stop(); } catch { } throw; }
        }

        private static void ExtractServiceResource(string name, string path)
        {
            using (var input = typeof(AmneziaService).Assembly.GetManifestResourceStream(name)) {
                if (input == null) throw new FileNotFoundException("Нет встроенного компонента " + name);
                using (var gzip = new GZipStream(input, CompressionMode.Decompress))
                using (var output = new FileStream(path, FileMode.Create, FileAccess.Write, FileShare.None)) gzip.CopyTo(output);
            }
        }

        private static void WaitForState(ServiceController service, ServiceControllerStatus wanted, int seconds)
        {
            var watch = Stopwatch.StartNew();
            while (watch.Elapsed.TotalSeconds < seconds) {
                service.Refresh();
                var status = service.Status;
                if (status == wanted) return;
                if (wanted == ServiceControllerStatus.Running && status == ServiceControllerStatus.Stopped) {
                    SERVICE_STATUS details;
                    if (QueryServiceStatus(service.ServiceHandle.DangerousGetHandle(), out details))
                        throw new InvalidOperationException("Служба AmneziaWG завершилась. Код Windows: " + details.Win32ExitCode + ", код службы: " + details.ServiceSpecificExitCode);
                    throw new InvalidOperationException("Служба AmneziaWG завершилась при запуске");
                }
                Thread.Sleep(200);
            }
            throw new System.TimeoutException("Истекло время ожидания службы AmneziaWG");
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct SERVICE_STATUS {
            public uint ServiceType, CurrentState, ControlsAccepted, Win32ExitCode, ServiceSpecificExitCode, CheckPoint, WaitHint;
        }
        [DllImport("advapi32.dll", SetLastError = true)]
        private static extern bool QueryServiceStatus(IntPtr service, out SERVICE_STATUS status);

        public void Stop()
        {
            if (!_started) return;
            using (var service = new ServiceController(Name)) {
                service.Refresh();
                if (service.Status != ServiceControllerStatus.Stopped) { service.Stop(); WaitForState(service, ServiceControllerStatus.Stopped, 20); }
            }
            _started = false;
        }

        public long[] Totals()
        {
            long rx = 0, tx = 0;
            using (var pipe = new NamedPipeClientStream(".", @"ProtectedPrefix\Administrators\AmneziaWG\" + Name, PipeDirection.InOut, PipeOptions.Asynchronous)) {
                pipe.Connect(500);
                var request = Encoding.ASCII.GetBytes("get=1\n\n");
                pipe.Write(request, 0, request.Length); pipe.Flush();
                var read = System.Threading.Tasks.Task.Run(() => {
                    using (var reader = new StreamReader(pipe, Encoding.UTF8)) {
                        string line;
                        while (!string.IsNullOrEmpty(line = reader.ReadLine())) {
                            long val;
                            if (line.StartsWith("rx_bytes=") && long.TryParse(line.Substring(9), out val)) rx += val;
                            if (line.StartsWith("tx_bytes=") && long.TryParse(line.Substring(9), out val)) tx += val;
                        }
                    }
                });
                if (!read.Wait(1000)) { pipe.Dispose(); throw new System.TimeoutException("AWG statistics timeout"); }
            }
            return new[] { rx, tx };
        }

        private static void RunSc(string args)
        {
            using (var process = Process.Start(new ProcessStartInfo(Path.Combine(Environment.SystemDirectory, "sc.exe"), args) { UseShellExecute = false, CreateNoWindow = true, RedirectStandardOutput = true, RedirectStandardError = true })) {
                var output = process.StandardOutput.ReadToEnd();
                process.WaitForExit();
                if (process.ExitCode != 0) throw new InvalidOperationException("Не удалось настроить службу AmneziaWG: " + output);
            }
        }

        [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)] private static extern IntPtr LoadLibrary(string path);
        [DllImport("kernel32.dll", CharSet = CharSet.Unicode)] private static extern bool SetDllDirectory(string path);
        [DllImport("kernel32.dll", CharSet = CharSet.Ansi)] private static extern IntPtr GetProcAddress(IntPtr module, string name);
        [UnmanagedFunctionPointer(CallingConvention.Cdecl, CharSet = CharSet.Unicode)]
        [return: MarshalAs(UnmanagedType.I1)]
        private delegate bool TunnelService([MarshalAs(UnmanagedType.LPWStr)] string config, [MarshalAs(UnmanagedType.LPWStr)] string name);

        public static void RunService(string configPath, string coreDir)
        {
            var config = File.ReadAllText(configPath);
            AmneziaConfigParser.ParseIni(config);
            SetDllDirectory(coreDir);
            // Go's Wintun loader searches application/system directories. Preload the
            // bundled DLL by absolute path so it also works from our extracted cache.
            if (LoadLibrary(Path.Combine(coreDir, "wintun.dll")) == IntPtr.Zero)
                throw new System.ComponentModel.Win32Exception(Marshal.GetLastWin32Error());
            var module = LoadLibrary(Path.Combine(coreDir, "tunnel.dll"));
            if (module == IntPtr.Zero) throw new System.ComponentModel.Win32Exception(Marshal.GetLastWin32Error());
            var entry = GetProcAddress(module, "WireGuardTunnelService");
            if (entry == IntPtr.Zero) throw new EntryPointNotFoundException("WireGuardTunnelService");
            var run = (TunnelService)Marshal.GetDelegateForFunctionPointer(entry, typeof(TunnelService));
            if (!run(config, Name)) Environment.ExitCode = 1;
        }
    }
}

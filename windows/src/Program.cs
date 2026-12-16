using System;
using System.Linq;
using System.Windows;

namespace ClientyYou.Windows
{
    public static class Program
    {
        [STAThread]
        public static void Main(string[] args)
        {
            AppDomain.CurrentDomain.UnhandledException += (sender, e) => DiagnosticLog.Write("ERROR", "APP", Convert.ToString(e.ExceptionObject));
            if (args != null && args.Length >= 4 && args[0] == "--apply-update") {
                AppUpdater.Apply(args);
                return;
            }
            if (args != null && args.Length == 3 && args[0] == "--awg-service") {
                AmneziaService.RunService(args[1], args[2]);
                return;
            }
            if (!SingleInstance.Acquire(args)) return;
            try {
                bool minimized = args != null && args.Any(a => a == "--minimized");
                bool autoConnect = args != null && args.Any(a => a == "--autoconnect");
                DiagnosticLog.Write("INFO", "APP", "Clienty You " + AppUpdater.CurrentVersion + " started; administrator=" + CoreManager.IsAdministrator());
                var app = new Application();
                var win = new MainWindow(minimized, autoConnect);
                SingleInstance.Attach(win);
                app.Run(win);
            } finally { SingleInstance.Release(); }
        }
    }
}

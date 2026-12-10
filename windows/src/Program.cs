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
            bool minimized = args != null && args.Any(a => a == "--minimized");
            bool autoConnect = args != null && args.Any(a => a == "--autoconnect");
            var app = new Application();
            var win = new MainWindow(minimized, autoConnect);
            app.Run(win);
        }
    }
}

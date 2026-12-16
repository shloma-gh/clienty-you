using System;
using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.Threading;
using System.Windows;
using System.Windows.Interop;

namespace ClientyYou.Windows
{
    internal static class SingleInstance
    {
        private static Mutex instance;
        private static readonly uint ActivateMessage = RegisterWindowMessage("ClientyYou.Activate.8B3582C1");
        public static bool Acquire(string[] args)
        {
            // An elevated replacement waits for the old UI to finish shutting down.
            int index = Array.IndexOf(args ?? new string[0], "--replace");
            int pid;
            if (index >= 0 && index + 1 < args.Length && int.TryParse(args[index + 1], out pid) && pid != Process.GetCurrentProcess().Id) {
                try { using (var old = Process.GetProcessById(pid)) old.WaitForExit(20000); }
                catch (ArgumentException) { }
            }
            var sid = WindowsIdentity.GetCurrent().User.Value;
            try {
                bool created;
                instance = new Mutex(false, @"Local\ClientyYou.UI." + sid, out created);
                if (created) return true;
                instance.Dispose(); instance = null;
            } catch (UnauthorizedAccessException) { /* An elevated instance owns the object. */ }
            if (Array.IndexOf(args ?? new string[0], "--minimized") < 0)
                PostMessage(new IntPtr(0xffff), ActivateMessage, IntPtr.Zero, IntPtr.Zero);
            return false;
        }
        public static void Attach(Window window)
        {
            window.SourceInitialized += (s, e) => {
                var handle = new WindowInteropHelper(window).Handle;
                ChangeWindowMessageFilterEx(handle, ActivateMessage, 1, IntPtr.Zero);
                HwndSource.FromHwnd(handle).AddHook((IntPtr hwnd, int msg, IntPtr wParam, IntPtr lParam, ref bool handled) => {
                    if ((uint)msg == ActivateMessage) {
                        window.Show();
                        if (window.WindowState == WindowState.Minimized) window.WindowState = WindowState.Normal;
                        window.Activate();
                        handled = true;
                    }
                    return IntPtr.Zero;
                });
            };
        }
        public static void Release() { if (instance != null) { instance.Dispose(); instance = null; } }
        [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern uint RegisterWindowMessage(string name);
        [DllImport("user32.dll", SetLastError = true)] private static extern bool PostMessage(IntPtr hwnd, uint msg, IntPtr wParam, IntPtr lParam);
        [DllImport("user32.dll", SetLastError = true)] private static extern bool ChangeWindowMessageFilterEx(IntPtr hwnd, uint msg, uint action, IntPtr changeInfo);
    }
}

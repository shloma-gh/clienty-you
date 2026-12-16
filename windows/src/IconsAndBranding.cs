using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Runtime.InteropServices;
using System.Windows.Media;

namespace ClientyYou.Windows
{
    public static class ClientyIconsWin
    {
        public static Geometry BrandMark { get { return Geometry.Parse("M3,4 L20,4 L20,7 L6.5,7 L6.5,17 L20,17 L20,20 L3,20 Z M11,10.5 L21,10.5 L21,13.5 L11,13.5 Z"); } }
        public static Geometry TunnelSwitch { get { return Geometry.Parse("M12,3.5 L12,11.5 M7.5,6 L4.5,6 L4.5,20.5 L19.5,20.5 L19.5,6 L16.5,6"); } }
        public static Geometry Nodes { get { return Geometry.Parse("M3,4.5 L21,4.5 L21,9.5 L3,9.5 Z M3,14.5 L21,14.5 L21,19.5 L3,19.5 Z M6.5,7 L8.5,7 M6.5,17 L8.5,17"); } }
        public static Geometry Routing { get { return Geometry.Parse("M3,12 L9.5,12 L14.5,6 L21,6 M9.5,12 L14.5,18 L21,18"); } }
        public static Geometry Settings { get { return Geometry.Parse("M3,6 L21,6 M3,12 L21,12 M3,18 L21,18 M7,4 L10,4 L10,8 L7,8 Z M14,10 L17,10 L17,14 L14,14 Z M9,16 L12,16 L12,20 L9,20 Z"); } }
        public static Geometry Logs { get { return Geometry.Parse("M3.5,4 L20.5,4 L20.5,20 L3.5,20 Z M7,9.5 L10,12 L7,14.5 M12,14.5 L17,14.5"); } }
        public static Geometry Folder { get { return Geometry.Parse("M3,5.25 L9.5,5.25 L11.5,7.75 L21,7.75 L21,18.75 L3,18.75 Z"); } }
        public static Geometry Refresh { get { return Geometry.Parse("M19.5,9.5 L19.5,5 L15,5 M4.5,12.5 L4.5,6 L11.5,6 M19.5,12.5 L19.5,19 L12.5,19"); } }
        public static Geometry Clipboard { get { return Geometry.Parse("M8,3.5 L16,3.5 L16,6.5 L8,6.5 Z M16,5 L19.5,5 L19.5,20.5 L4.5,20.5 L4.5,5 L8,5 M8.5,11.5 L15.5,11.5 M8.5,15.5 L13.5,15.5"); } }
        public static Geometry Plus { get { return Geometry.Parse("M12,4.5 L12,19.5 M4.5,12 L19.5,12"); } }
        public static Geometry ExternalLink { get { return Geometry.Parse("M13.5,4.5 L19.5,4.5 L19.5,10.5 M19.5,4.5 L11,13 M10,6.5 L4.5,6.5 L4.5,19.5 L17.5,19.5 L17.5,14"); } }
        public static Geometry Lock { get { return Geometry.Parse("M5,10.5 L19,10.5 L19,20.5 L5,20.5 Z M8,10.5 L8,6.5 L12,3.5 L16,6.5 L16,10.5"); } }
        public static Geometry Dns { get { return Geometry.Parse("M4,4 L20,4 L20,20 L4,20 Z M4,12 L20,12 M12,4 L12,20"); } }
        public static Geometry Cpu { get { return Geometry.Parse("M6.5,6.5 L17.5,6.5 L17.5,17.5 L6.5,17.5 Z M10,3.5 L10,6.5 M14,3.5 L14,6.5 M10,17.5 L10,20.5 M14,17.5 L14,20.5"); } }
        public static Geometry Palette { get { return Geometry.Parse("M12,4 C7.58,4 4,7.58 4,12 C4,16.42 7.58,20 12,20 C13.1,20 14,19.1 14,18 C14,17.5 13.8,17 13.5,16.7 C13.2,16.3 13,15.9 13,15.5 C13,14.67 13.67,14 14.5,14 L16,14 C18.21,14 20,12.21 20,10 C20,6.69 16.42,4 12,4 Z M8,11 L8.01,11 M10,7.8 L10.01,7.8 M14,7.8 L14.01,7.8 M16.4,10.6 L16.41,10.6"); } }
        public static Geometry ChevronRight { get { return Geometry.Parse("M9.5,6 L15.5,12 L9.5,18"); } }
        public static Geometry ChevronLeft { get { return Geometry.Parse("M19,12 L5,12 M10.5,6.5 L5,12 L10.5,17.5"); } }

        public static Icon CreateTrayIcon(bool connected)
        {
            using (var bmp = new Bitmap(32, 32))
            using (var g = Graphics.FromImage(bmp))
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                g.Clear(System.Drawing.Color.FromArgb(248, 247, 244));

                using (var borderPen = new System.Drawing.Pen(System.Drawing.Color.FromArgb(20, 20, 19), 2f))
                {
                    g.DrawRectangle(borderPen, 1, 1, 29, 29);
                }

                // Architectural C-conduit
                using (var inkBrush = new SolidBrush(System.Drawing.Color.FromArgb(20, 20, 19)))
                {
                    g.FillRectangle(inkBrush, 7, 7, 18, 3);
                    g.FillRectangle(inkBrush, 7, 7, 3, 18);
                    g.FillRectangle(inkBrush, 7, 22, 18, 3);
                }

                // Accent split bar (green when connected, terracotta when idle)
                var barColor = connected
                    ? System.Drawing.Color.FromArgb(31, 94, 59)
                    : System.Drawing.Color.FromArgb(194, 73, 43);
                using (var barBrush = new SolidBrush(barColor))
                {
                    g.FillRectangle(barBrush, 14, 14, 12, 4);
                }

                var handle = bmp.GetHicon();
                try { using (var icon = Icon.FromHandle(handle)) return (Icon)icon.Clone(); }
                finally { DestroyIcon(handle); }
            }
        }
        [DllImport("user32.dll")] private static extern bool DestroyIcon(IntPtr handle);
    }
}

using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Linq;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Shapes;
using System.Windows.Threading;
using Microsoft.Win32;
using WpfPath = System.Windows.Shapes.Path;
using WpfColor = System.Windows.Media.Color;
using WpfBrush = System.Windows.Media.Brush;
using WpfBrushes = System.Windows.Media.Brushes;

namespace ClientyYou.Windows
{
    public class WinPalette
    {
        public WpfColor Bg, SurfaceLow, Surface, SurfaceHigh, Ink, InkMuted, Hairline, Accent, OnAccent;
        public WpfColor PrimaryContainer, OnPrimaryContainer, SecondaryContainer, OnSecondaryContainer, Connected, Error, Warning;
        public WpfColor GradHeroStart, GradHeroEnd, GradActiveStart, GradActiveEnd, GradBgTop, GradBgMid;
        public bool IsDark;
        public bool HasGradient;

        public static WinPalette Build(ThemeMode mode, AccentChoice accentChoice, GradientPreset gradPreset)
        {
            bool dark = mode == ThemeMode.Graphite || (mode == ThemeMode.System && IsWindowsDark());

            // Determine unified seed accent & Material You gradient stops
            WpfColor g1, g2;
            if (gradPreset == GradientPreset.Signature)
            {
                g1 = dark ? WpfColor.FromRgb(255, 181, 158) : WpfColor.FromRgb(194, 73, 43);
                g2 = dark ? WpfColor.FromRgb(240, 198, 146) : WpfColor.FromRgb(214, 114, 58);
            }
            else if (gradPreset == GradientPreset.SageMint)
            {
                g1 = dark ? WpfColor.FromRgb(140, 214, 167) : WpfColor.FromRgb(31, 94, 59);
                g2 = dark ? WpfColor.FromRgb(142, 202, 208) : WpfColor.FromRgb(49, 116, 112);
            }
            else if (gradPreset == GradientPreset.CobaltMist)
            {
                g1 = dark ? WpfColor.FromRgb(180, 197, 255) : WpfColor.FromRgb(36, 72, 168);
                g2 = dark ? WpfColor.FromRgb(208, 184, 248) : WpfColor.FromRgb(86, 78, 168);
            }
            else if (gradPreset == GradientPreset.WarmPlum)
            {
                g1 = dark ? WpfColor.FromRgb(235, 178, 204) : WpfColor.FromRgb(125, 62, 92);
                g2 = dark ? WpfColor.FromRgb(242, 194, 165) : WpfColor.FromRgb(176, 98, 78);
            }
            else
            {
                WpfColor seed;
                if (accentChoice == AccentChoice.WindowsAccent)
                {
                    seed = SystemParameters.WindowGlassColor;
                    if (seed.A < 10) seed = WpfColor.FromRgb(194, 73, 43);
                    if (dark) seed = AdaptAccentForDark(seed);
                }
                else if (accentChoice == AccentChoice.Forest) seed = dark ? WpfColor.FromRgb(140, 214, 167) : WpfColor.FromRgb(31, 94, 59);
                else if (accentChoice == AccentChoice.Cobalt) seed = dark ? WpfColor.FromRgb(180, 197, 255) : WpfColor.FromRgb(30, 64, 175);
                else seed = dark ? WpfColor.FromRgb(255, 181, 160) : WpfColor.FromRgb(194, 73, 43);

                g1 = seed;
                g2 = ShiftHue(seed, 30.0);
            }

            WpfColor acc = g1;
            var p = new WinPalette
            {
                IsDark = dark,
                Accent = acc,
                HasGradient = gradPreset != GradientPreset.None,
                GradHeroStart = g1,
                GradHeroEnd = g2
            };

            if (dark)
            {
                p.Bg = Mix(acc, WpfColor.FromRgb(20, 20, 19), 0.03);
                p.SurfaceLow = Mix(acc, WpfColor.FromRgb(28, 27, 25), 0.05);
                p.Surface = Mix(acc, WpfColor.FromRgb(35, 34, 31), 0.07);
                p.SurfaceHigh = Mix(acc, WpfColor.FromRgb(45, 43, 40), 0.09);
                p.Ink = WpfColor.FromRgb(243, 241, 236);
                p.InkMuted = WpfColor.FromRgb(168, 163, 154);
                p.Hairline = Mix(acc, WpfColor.FromRgb(56, 54, 50), 0.12);
                p.OnAccent = WpfColor.FromRgb(24, 21, 19);
                p.PrimaryContainer = Mix(acc, WpfColor.FromRgb(36, 34, 31), 0.28);
                p.OnPrimaryContainer = p.Ink;
                p.SecondaryContainer = Mix(acc, WpfColor.FromRgb(44, 41, 38), 0.22);
                p.OnSecondaryContainer = p.Ink;
                p.Connected = WpfColor.FromRgb(140, 214, 167);
                p.Error = WpfColor.FromRgb(255, 180, 171);
                p.Warning = WpfColor.FromRgb(233, 185, 110);
            }
            else
            {
                p.Bg = Mix(acc, WpfColor.FromRgb(248, 247, 244), 0.02);
                p.SurfaceLow = Mix(acc, WpfColor.FromRgb(243, 240, 234), 0.04);
                p.Surface = Mix(acc, WpfColor.FromRgb(237, 233, 225), 0.06);
                p.SurfaceHigh = Mix(acc, WpfColor.FromRgb(228, 223, 212), 0.08);
                p.Ink = WpfColor.FromRgb(20, 20, 19);
                p.InkMuted = WpfColor.FromRgb(100, 97, 90);
                p.Hairline = Mix(acc, WpfColor.FromRgb(214, 209, 198), 0.12);
                p.OnAccent = WpfColor.FromRgb(248, 247, 244);
                p.PrimaryContainer = Mix(acc, WpfColor.FromRgb(250, 248, 245), 0.22);
                p.OnPrimaryContainer = p.Ink;
                p.SecondaryContainer = Mix(acc, WpfColor.FromRgb(235, 231, 223), 0.18);
                p.OnSecondaryContainer = p.Ink;
                p.Connected = WpfColor.FromRgb(31, 94, 59);
                p.Error = WpfColor.FromRgb(179, 38, 30);
                p.Warning = WpfColor.FromRgb(154, 91, 19);
            }

            // Connected state swaps to soft tonal Material You container blend
            p.GradActiveStart = Mix(p.Connected, p.Surface, dark ? 0.28 : 0.22);
            p.GradActiveEnd = Mix(g2, p.SurfaceLow, dark ? 0.22 : 0.16);

            // Smooth full-window Material You tonal gradient (no patchy dark top smear)
            p.GradBgTop = Mix(g1, p.Bg, dark ? 0.08 : 0.08);
            p.GradBgMid = Mix(g2, p.Bg, dark ? 0.04 : 0.04);
            return p;
        }

        private static WpfColor AdaptAccentForDark(WpfColor c)
        {
            double r = c.R / 255.0, g = c.G / 255.0, b = c.B / 255.0;
            double max = Math.Max(r, Math.Max(g, b)), min = Math.Min(r, Math.Min(g, b));
            double h = 0, s = 0, l = (max + min) / 2.0;
            if (max != min)
            {
                double d = max - min;
                s = l > 0.5 ? d / (2.0 - max - min) : d / (max + min);
                if (max == r) h = (g - b) / d + (g < b ? 6 : 0);
                else if (max == g) h = (b - r) / d + 2;
                else h = (r - g) / d + 4;
                h /= 6.0;
            }
            return HslToRgb(h, Math.Min(0.80, Math.Max(0.45, s)), Math.Max(0.74, l));
        }

        public WpfBrush RootBackgroundBrush()
        {
            if (!HasGradient) return new SolidColorBrush(Bg);
            var lgb = new LinearGradientBrush
            {
                StartPoint = new Point(0, 0),
                EndPoint = new Point(1, 1)
            };
            lgb.GradientStops.Add(new GradientStop(GradBgTop, 0.0));
            lgb.GradientStops.Add(new GradientStop(GradBgMid, 0.52));
            lgb.GradientStops.Add(new GradientStop(Bg, 1.0));
            return lgb;
        }

        public WpfBrush HeroBrush(bool running)
        {
            if (!HasGradient) return new SolidColorBrush(running ? PrimaryContainer : Accent);
            var lgb = new LinearGradientBrush { StartPoint = new Point(0, 0), EndPoint = new Point(1, 1) };
            lgb.GradientStops.Add(new GradientStop(running ? GradActiveStart : GradHeroStart, 0.0));
            lgb.GradientStops.Add(new GradientStop(running ? GradActiveEnd : GradHeroEnd, 1.0));
            return lgb;
        }

        public WpfBrush PrimaryPillBrush()
        {
            if (!HasGradient) return new SolidColorBrush(Accent);
            var lgb = new LinearGradientBrush { StartPoint = new Point(0, 0), EndPoint = new Point(1, 1) };
            lgb.GradientStops.Add(new GradientStop(GradHeroStart, 0.0));
            lgb.GradientStops.Add(new GradientStop(GradHeroEnd, 1.0));
            return lgb;
        }

        public WpfBrush SoftContainerBrush()
        {
            if (!HasGradient) return new SolidColorBrush(SecondaryContainer);
            var lgb = new LinearGradientBrush { StartPoint = new Point(0, 0), EndPoint = new Point(1, 1) };
            lgb.GradientStops.Add(new GradientStop(Mix(GradHeroStart, SecondaryContainer, 0.26), 0.0));
            lgb.GradientStops.Add(new GradientStop(Mix(GradHeroEnd, SecondaryContainer, 0.20), 1.0));
            return lgb;
        }

        public static string GradientNameRu(GradientPreset g)
        {
            if (g == GradientPreset.Signature) return "Терракота · Персик";
            if (g == GradientPreset.Dynamic) return "Динамический (от акцента)";
            if (g == GradientPreset.SageMint) return "Шалфей · Мята";
            if (g == GradientPreset.CobaltMist) return "Кобальт · Лазурь";
            if (g == GradientPreset.WarmPlum) return "Слива · Крем";
            return "Без градиента";
        }

        public static string ThemeNameRu(ThemeMode t)
        {
            if (t == ThemeMode.Paper) return "Светлая (#F8F7F4)";
            if (t == ThemeMode.Graphite) return "Тёмная (#141413)";
            return "Системная";
        }

        public static string AccentNameRu(AccentChoice a)
        {
            if (a == AccentChoice.Terracotta) return "Терракотовый";
            if (a == AccentChoice.Forest) return "Лесной";
            if (a == AccentChoice.Cobalt) return "Кобальтовый";
            return "Цвет Windows";
        }

        public static string TunnelModeRu(WinTunnelMode m)
        {
            if (m == WinTunnelMode.TunWintun) return "TUN (Wintun)";
            if (m == WinTunnelMode.LocalProxyOnly) return "Только локальный прокси";
            return "Системный прокси";
        }

        private static WpfColor ShiftHue(WpfColor c, double deg)
        {
            double r = c.R / 255.0, g = c.G / 255.0, b = c.B / 255.0;
            double max = Math.Max(r, Math.Max(g, b)), min = Math.Min(r, Math.Min(g, b));
            double h = 0, s = 0, l = (max + min) / 2.0;
            if (max != min)
            {
                double d = max - min;
                s = l > 0.5 ? d / (2.0 - max - min) : d / (max + min);
                if (max == r) h = (g - b) / d + (g < b ? 6 : 0);
                else if (max == g) h = (b - r) / d + 2;
                else h = (r - g) / d + 4;
                h /= 6.0;
            }
            h = (h + deg / 360.0) % 1.0;
            if (h < 0) h += 1.0;
            return HslToRgb(h, Math.Max(0.28, Math.Min(0.75, s)), l);
        }

        private static WpfColor HslToRgb(double h, double s, double l)
        {
            double r = l, g = l, b = l;
            if (s != 0)
            {
                double q = l < 0.5 ? l * (1 + s) : l + s - l * s;
                double p = 2 * l - q;
                r = Hue2Rgb(p, q, h + 1.0 / 3.0);
                g = Hue2Rgb(p, q, h);
                b = Hue2Rgb(p, q, h - 1.0 / 3.0);
            }
            return WpfColor.FromRgb((byte)(r * 255), (byte)(g * 255), (byte)(b * 255));
        }

        private static double Hue2Rgb(double p, double q, double t)
        {
            if (t < 0) t += 1;
            if (t > 1) t -= 1;
            if (t < 1.0 / 6.0) return p + (q - p) * 6.0 * t;
            if (t < 1.0 / 2.0) return q;
            if (t < 2.0 / 3.0) return p + (q - p) * (2.0 / 3.0 - t) * 6.0;
            return p;
        }

        private static WpfColor Mix(WpfColor a, WpfColor b, double ratioA)
        {
            return WpfColor.FromRgb(
                (byte)(a.R * ratioA + b.R * (1 - ratioA)),
                (byte)(a.G * ratioA + b.G * (1 - ratioA)),
                (byte)(a.B * ratioA + b.B * (1 - ratioA))
            );
        }

        private static bool IsWindowsDark()
        {
            try
            {
                using (var k = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize"))
                {
                    if (k != null)
                    {
                        var v = k.GetValue("AppsUseLightTheme");
                        if (v != null && Convert.ToInt32(v) == 0) return true;
                    }
                }
            }
            catch { }
            return false;
        }
    }

    public class MainWindow : Window
    {
        private readonly AppStateData _state;
        private readonly CoreManager _core;
        private readonly System.Windows.Forms.NotifyIcon _tray;
        private readonly DispatcherTimer _uiTimer;
        private WinPalette _pal;

        // 0=Tunnel, 1=Nodes, 2=Routing, 3=Settings, 4=Logs
        private int _activeTab = 0;
        private int _routingSubTab = 0; // 0=Routes, 1=Rules, 2=DNS
        private string _settingsCat = "root";
        private string _logFilter = null;
        private ProtocolType? _protocolFilter = null;
        private string _nodeSearchQuery = "";
        private readonly Dictionary<string, bool> _expandedFolders = new Dictionary<string, bool>();
        private readonly bool _autoConnectArg;
        private bool _forceExit = false;
        private bool _trayDisposed;
        private bool _connectionBusy;
        private bool _closingAfterStop;
        private readonly DispatcherTimer _updateTimer;
        private bool _updateChecking;
        private AppUpdate _pendingUpdate;

        private Border _rootHost;
        private ScrollViewer _contentScroll;
        private Border _bottomNavBar;
        private Grid _bottomNavGrid;
        private TextBlock _statusBanner;

        private TextBlock _lblSessionHeader;
        private TextBlock _lblRxSpeed;
        private TextBlock _lblTxSpeed;
        private FrameworkElement _logsButton;
        private Grid _header;

        public MainWindow(bool startMinimized, bool autoConnect = false)
        {
            _autoConnectArg = autoConnect;
            _state = StateStorage.Load();
            _core = new CoreManager();
            _pal = WinPalette.Build(_state.Settings.ThemeMode, _state.Settings.AccentChoice, _state.Settings.GradientPreset);

            Title = "Clienty You";
            Width = 880;
            Height = 660;
            MinWidth = 640;
            MinHeight = 480;
            WindowStartupLocation = WindowStartupLocation.CenterScreen;
            using (var appIco = ClientyIconsWin.CreateTrayIcon(false))
            {
                Icon = System.Windows.Interop.Imaging.CreateBitmapSourceFromHIcon(
                    appIco.Handle, Int32Rect.Empty, System.Windows.Media.Imaging.BitmapSizeOptions.FromEmptyOptions());
            }

            _tray = BuildTrayIcon();
            _core.StateChanged += () => Dispatcher.BeginInvoke(new Action(() => { UpdateTrayState(); RenderCurrentTab(); }));
            _core.TrafficUpdated += () => Dispatcher.BeginInvoke(new Action(UpdateTrafficLabels));
            _core.LogAdded += (entry) => Dispatcher.BeginInvoke(new Action(() => { if (_activeTab == 4) RenderCurrentTab(); }));

            _uiTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(1) };
            _uiTimer.Tick += (s, e) => UpdateTrafficLabels();
            _uiTimer.Start();
            _updateTimer = new DispatcherTimer { Interval = TimeSpan.FromHours(6) };
            _updateTimer.Tick += (s, e) => { if (_state.Settings.AutoUpdateApplication) CheckApplicationUpdate(false); };
            _updateTimer.Start();

            BuildShell();
            RenderBottomBar();
            RenderCurrentTab();

            Closing += async (s, e) =>
            {
                if (_closingAfterStop) return;
                if (!_forceExit && _state.Settings.MinimizeToTrayOnClose)
                {
                    e.Cancel = true;
                    Hide();
                    _tray.ShowBalloonTip(1500, "Clienty You", _core.IsRunning ? "Туннель продолжает работу в фоне" : "Свёрнуто в системный трей", System.Windows.Forms.ToolTipIcon.Info);
                }
                else
                {
                    e.Cancel = true;
                    if (_connectionBusy) { ShowBanner("Дождитесь завершения операции с туннелем"); return; }
                    _connectionBusy = true;
                    try { await Task.Run(() => _core.Stop()); }
                    finally { _connectionBusy = false; }
                    _closingAfterStop = true;
                    _updateTimer.Stop();
                    DisposeTray();
                    Close();
                }
            };

            Loaded += async (s, e) =>
            {
                if (startMinimized) Hide();
                if (_state.Settings.AutoUpdateApplication) CheckApplicationUpdate(false);
                if (_autoConnectArg && GetSelectedNode() != null && !_core.IsRunning)
                    ToggleConnection();
                if (_state.Settings.AutoUpdateSubscriptions && _state.Subscriptions.Count > 0)
                    await RefreshStaleSubscriptionsAsync();
                if (!_autoConnectArg && _state.Settings.AutoConnectOnLaunch && GetSelectedNode() != null && !_core.IsRunning)
                    ToggleConnection();
            };
        }

        private System.Windows.Forms.NotifyIcon BuildTrayIcon()
        {
            var menu = new System.Windows.Forms.ContextMenuStrip();
            menu.Items.Add("Открыть Clienty You", null, (s, e) => { Show(); WindowState = WindowState.Normal; Activate(); });
            menu.Items.Add("Подключить / Отключить", null, (s, e) => Dispatcher.Invoke(ToggleConnection));
            menu.Items.Add("-");
            menu.Items.Add("Выход", null, (s, e) => { _forceExit = true; Show(); Close(); });

            var ni = new System.Windows.Forms.NotifyIcon
            {
                Icon = ClientyIconsWin.CreateTrayIcon(false),
                Text = "Clienty You — Отключен",
                Visible = true,
                ContextMenuStrip = menu
            };
            ni.DoubleClick += (s, e) => { Show(); WindowState = WindowState.Normal; Activate(); };
            return ni;
        }

        private void UpdateTrayState()
        {
            if (_trayDisposed) return;
            var oldIcon = _tray.Icon;
            _tray.Icon = ClientyIconsWin.CreateTrayIcon(_core.IsRunning);
            if (oldIcon != null) oldIcon.Dispose();
            var n = GetSelectedNode();
            var text = _core.IsRunning ? "Clienty You — " + (n != null ? n.Name : "Подключен") : "Clienty You — Отключен";
            _tray.Text = text.Length > 63 ? text.Substring(0, 63) : text;
        }

        private void DisposeTray()
        {
            if (_trayDisposed) return;
            _trayDisposed = true;
            var icon = _tray.Icon;
            _tray.Visible = false;
            _tray.Dispose();
            if (icon != null) icon.Dispose();
        }

        private async void CheckApplicationUpdate(bool manual)
        {
            if (_updateChecking) { if (manual) ShowBanner("Проверка обновлений уже идёт"); return; }
            if (_pendingUpdate != null) { if (manual) OfferApplicationUpdate(); return; }
            _updateChecking = true;
            if (manual) ShowBanner("Проверка обновлений...");
            try {
                var update = await AppUpdater.CheckAndDownloadAsync();
                if (_forceExit || _closingAfterStop || !IsLoaded) return;
                if (update == null) {
                    if (manual) ShowBanner("Установлена последняя версия");
                    return;
                }
                _pendingUpdate = update;
                if (_activeTab == 3) RenderCurrentTab();
                _core.AppendLog("INFO", "UPDATE", "Обновление " + update.Version + " загружено и проверено");
                if (IsVisible) OfferApplicationUpdate();
                else if (!_trayDisposed) _tray.ShowBalloonTip(5000, "Clienty You", "Обновление " + update.Version + " готово. Откройте настройки для установки.", System.Windows.Forms.ToolTipIcon.Info);
            } catch (Exception ex) {
                _core.AppendLog("WARN", "UPDATE", "Ошибка проверки обновлений: " + ex.GetBaseException().Message);
                if (manual && !_closingAfterStop) ShowBanner("Не удалось проверить обновления: " + ex.GetBaseException().Message);
            } finally { _updateChecking = false; }
        }

        private void OfferApplicationUpdate()
        {
            if (_pendingUpdate == null || _connectionBusy) return;
            string warning = _core.IsRunning ? " VPN будет отключён и подключён заново." : "";
            if (MessageBox.Show(this, "Версия " + _pendingUpdate.Version + " готова к установке. Перезапустить приложение?" + warning,
                "Обновление Clienty You", MessageBoxButton.YesNo, MessageBoxImage.Information) != MessageBoxResult.Yes) return;
            try {
                StateStorage.Save(_state);
                AppUpdater.StartInstaller(_pendingUpdate, _core.IsRunning);
                _forceExit = true;
                Show();
                Close();
            } catch (Exception ex) { ShowBanner("Не удалось установить обновление: " + ex.GetBaseException().Message); }
        }

        private void BuildShell()
        {
            var mainGrid = new Grid();
            mainGrid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            mainGrid.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
            mainGrid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });

            var header = _header = new Grid { Margin = new Thickness(28, 20, 28, 0) };
            Grid.SetRow(header, 0);

            var bodyOverlay = new Grid();
            _contentScroll = new ScrollViewer { VerticalScrollBarVisibility = ScrollBarVisibility.Auto, Padding = new Thickness(28, 16, 28, 20) };
            _statusBanner = new TextBlock
            {
                Padding = new Thickness(16, 12, 16, 12),
                FontSize = 13,
                VerticalAlignment = VerticalAlignment.Bottom,
                Margin = new Thickness(28, 0, 28, 12),
                Visibility = Visibility.Collapsed
            };
            bodyOverlay.Children.Add(_contentScroll);
            bodyOverlay.Children.Add(_statusBanner);
            Grid.SetRow(bodyOverlay, 1);

            _bottomNavGrid = new Grid { Height = 72, MaxWidth = 640 };
            for (int i = 0; i < 4; i++) _bottomNavGrid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
            _bottomNavBar = new Border { Child = _bottomNavGrid };
            Grid.SetRow(_bottomNavBar, 2);

            mainGrid.Children.Add(header);
            mainGrid.Children.Add(bodyOverlay);
            mainGrid.Children.Add(_bottomNavBar);

            _rootHost = new Border { Child = mainGrid };
            Content = _rootHost;
            ApplyPalette();
        }

        private void RefreshHeader()
        {
            _header.Children.Clear();
            var brand = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
            brand.Children.Add(new Border { Width = 36, Height = 36, CornerRadius = new CornerRadius(12), Background = _pal.SoftContainerBrush(), Child = IconPath(ClientyIconsWin.BrandMark, _pal.OnSecondaryContainer, 18, true) });
            brand.Children.Add(new TextBlock { Text = "Clienty You", FontSize = 20, FontWeight = FontWeights.Bold, Foreground = Brush(_pal.Ink), Margin = new Thickness(12, 0, 0, 0), VerticalAlignment = VerticalAlignment.Center });
            _header.Children.Add(brand);
            _logsButton = TonalIconButton(ClientyIconsWin.Logs, () => { _activeTab = 4; RenderCurrentTab(); });
            _logsButton.HorizontalAlignment = HorizontalAlignment.Right;
            _logsButton.VerticalAlignment = VerticalAlignment.Top;
            _logsButton.ToolTip = "Журнал диагностики";
            _logsButton.Visibility = _activeTab == 4 ? Visibility.Hidden : Visibility.Visible;
            _header.Children.Add(_logsButton);
        }

        private void ApplyPalette()
        {
            _pal = WinPalette.Build(_state.Settings.ThemeMode, _state.Settings.AccentChoice, _state.Settings.GradientPreset);
            RefreshHeader();
            _rootHost.Background = _pal.RootBackgroundBrush();
            _bottomNavBar.Background = Brush(_pal.Surface);
            _bottomNavBar.BorderBrush = Brush(_pal.Hairline);
            _bottomNavBar.BorderThickness = new Thickness(0, 1, 0, 0);
            _statusBanner.Background = Brush(_pal.Ink);
            _statusBanner.Foreground = Brush(_pal.Bg);
        }

        private void ShowBanner(string msg)
        {
            _statusBanner.Text = msg;
            _statusBanner.Visibility = Visibility.Visible;
            var t = new DispatcherTimer { Interval = TimeSpan.FromSeconds(3) };
            t.Tick += (s, e) => { _statusBanner.Visibility = Visibility.Collapsed; t.Stop(); };
            t.Start();
        }

        private void RenderBottomBar()
        {
            _bottomNavGrid.Children.Clear();
            _bottomNavBar.Visibility = _activeTab == 4 ? Visibility.Collapsed : Visibility.Visible;
            if (_activeTab == 4) return;

            var items = new[]
            {
                Tuple.Create(0, "Туннель", ClientyIconsWin.TunnelSwitch),
                Tuple.Create(1, "Узлы", ClientyIconsWin.Nodes),
                Tuple.Create(2, "Маршруты", ClientyIconsWin.Routing),
                Tuple.Create(3, "Настройки", ClientyIconsWin.Settings)
            };

            foreach (var item in items)
            {
                int tabIdx = item.Item1;
                bool sel = _activeTab == tabIdx;
                var cell = new StackPanel
                {
                    VerticalAlignment = VerticalAlignment.Center,
                    HorizontalAlignment = HorizontalAlignment.Center,
                    Cursor = Cursors.Hand
                };

                var pill = new Border
                {
                    Width = 60, Height = 30,
                    CornerRadius = new CornerRadius(15),
                    HorizontalAlignment = HorizontalAlignment.Center,
                    Background = sel ? _pal.SoftContainerBrush() : WpfBrushes.Transparent,
                    Child = IconPath(item.Item3, sel ? _pal.OnSecondaryContainer : _pal.InkMuted, 18, false)
                };
                var lbl = new TextBlock
                {
                    Text = item.Item2,
                    FontSize = 11,
                    FontWeight = sel ? FontWeights.SemiBold : FontWeights.Medium,
                    Foreground = Brush(sel ? _pal.Ink : _pal.InkMuted),
                    HorizontalAlignment = HorizontalAlignment.Center,
                    Margin = new Thickness(0, 4, 0, 0)
                };
                cell.Children.Add(pill);
                cell.Children.Add(lbl);

                var clickHost = new Border { Background = WpfBrushes.Transparent, Child = cell, Cursor = Cursors.Hand };
                clickHost.MouseLeftButtonUp += (s, e) => { _activeTab = tabIdx; if (tabIdx != 3) _settingsCat = "root"; RenderBottomBar(); RenderCurrentTab(); };
                Grid.SetColumn(clickHost, tabIdx);
                _bottomNavGrid.Children.Add(clickHost);
            }
        }

        private void RenderCurrentTab()
        {
            if (_logsButton != null) _logsButton.Visibility = _activeTab == 4 ? Visibility.Hidden : Visibility.Visible;
            _lblSessionHeader = null;
            _lblRxSpeed = null;
            _lblTxSpeed = null;
            RenderBottomBar();
            if (_activeTab == 0) _contentScroll.Content = new Border { MaxWidth = 740, Child = BuildTunnelPage() };
            else if (_activeTab == 1) _contentScroll.Content = new Border { MaxWidth = 740, Child = BuildNodesPage() };
            else if (_activeTab == 2) _contentScroll.Content = new Border { MaxWidth = 740, Child = BuildRoutingPage() };
            else if (_activeTab == 3) _contentScroll.Content = new Border { MaxWidth = 740, Child = BuildSettingsPage() };
            else _contentScroll.Content = new Border { MaxWidth = 740, Child = BuildLogsPage() };
        }

        // ==================== 1. TUNNEL SCREEN ====================
        private UIElement BuildTunnelPage()
        {
            var stack = new StackPanel();
            var node = GetSelectedNode();
            bool running = _core.IsRunning;

            // Clean Status Headline
            stack.Children.Add(new TextBlock
            {
                Text = running ? "АКТИВЕН" : "ОТКЛЮЧЕНО",
                FontSize = 11, FontWeight = FontWeights.Medium,
                Foreground = Brush(running ? _pal.Connected : _pal.InkMuted),
                FontFamily = new FontFamily("Consolas")
            });
            stack.Children.Add(new TextBlock
            {
                Text = running ? "Туннель активен" : "Отключено",
                FontSize = 30, FontWeight = FontWeights.Bold,
                Foreground = Brush(_pal.Ink),
                Margin = new Thickness(0, 4, 0, 16)
            });

            if (!string.IsNullOrEmpty(_core.LastError))
            {
                stack.Children.Add(new TextBlock
                {
                    Text = _core.LastError,
                    FontSize = 12, Foreground = Brush(_pal.Error),
                    TextWrapping = TextWrapping.Wrap,
                    Margin = new Thickness(0, 0, 0, 12)
                });
            }

            if (node == null)
            {
                var emptyCard = Card(28, _pal.SurfaceLow);
                var ec = new StackPanel { Margin = new Thickness(6) };
                ec.Children.Add(new TextBlock { Text = "Нет активного профиля", FontSize = 18, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink) });
                ec.Children.Add(new TextBlock { Text = "Импортируйте ссылку конфигурации или добавьте сервер вручную во вкладке «Узлы».", FontSize = 13, Foreground = Brush(_pal.InkMuted), TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 6, 0, 18) });
                ec.Children.Add(ActionBtn("Добавить узел", true, () => { _activeTab = 1; RenderCurrentTab(); }, ClientyIconsWin.Plus));
                emptyCard.Child = ec;
                stack.Children.Add(emptyCard);
            }
            else
            {
                var heroFg = running ? _pal.OnPrimaryContainer : _pal.OnAccent;
                var heroCard = new Border
                {
                    CornerRadius = new CornerRadius(28),
                    Background = _pal.HeroBrush(running),
                    Padding = new Thickness(16),
                    Cursor = Cursors.Hand
                };
                heroCard.MouseLeftButtonUp += (s, e) => ToggleConnection();

                var hc = new StackPanel { Margin = new Thickness(4) };
                var topRow = new DockPanel();
                var iconWrap = new Border
                {
                    Width = 46, Height = 46, CornerRadius = new CornerRadius(14),
                    VerticalAlignment = VerticalAlignment.Center,
                    Background = new SolidColorBrush(WpfColor.FromArgb(36, heroFg.R, heroFg.G, heroFg.B)),
                    Child = IconPath(ClientyIconsWin.TunnelSwitch, heroFg, 22, false)
                };
                DockPanel.SetDock(iconWrap, Dock.Left);

                var pill = new Border
                {
                    CornerRadius = new CornerRadius(14),
                    Padding = new Thickness(16, 10, 16, 10),
                    Background = new SolidColorBrush(WpfColor.FromArgb(46, heroFg.R, heroFg.G, heroFg.B)),
                    HorizontalAlignment = HorizontalAlignment.Right,
                    VerticalAlignment = VerticalAlignment.Center,
                    Child = new TextBlock { Text = running ? "Отключить" : "Подключить", FontWeight = FontWeights.Bold, FontSize = 13, Foreground = Brush(heroFg) }
                };
                DockPanel.SetDock(pill, Dock.Right);
                topRow.Children.Add(iconWrap);
                topRow.Children.Add(pill);

                var sub = _state.Subscriptions.FirstOrDefault(x => x.Id == node.SubscriptionId);
                string primaryTitle = (sub != null && !string.IsNullOrWhiteSpace(sub.Name))
                    ? sub.Name
                    : (!string.IsNullOrWhiteSpace(node.SubscriptionName) && node.SubscriptionName != "Локальные профили" ? node.SubscriptionName : node.Name);

                hc.Children.Add(topRow);
                hc.Children.Add(new TextBlock { Text = primaryTitle, FontSize = 24, FontWeight = FontWeights.Bold, Foreground = Brush(heroFg), TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 20, 0, 4) });
                if (primaryTitle != node.Name)
                {
                    hc.Children.Add(new TextBlock { Text = node.Name, FontSize = 15, FontWeight = FontWeights.SemiBold, Foreground = Brush(heroFg), Opacity = 0.92, TextWrapping = TextWrapping.Wrap });
                }
                hc.Children.Add(new TextBlock { Text = string.Format("{0} · {1}:{2}", node.Protocol, node.Host, node.Port), FontSize = 12, Foreground = Brush(heroFg), Opacity = 0.78, Margin = new Thickness(0, 4, 0, 0) });

                heroCard.Child = hc;
                stack.Children.Add(heroCard);

                // Two Clean Summary Tiles: Session/Speed & Ping
                var row = new Grid { Margin = new Thickness(0, 14, 0, 14) };
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(12) });
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });

                var speedCard = Card(22, _pal.SurfaceLow);
                var sc = new StackPanel();
                _lblSessionHeader = new TextBlock { Text = "СКОРОСТЬ", FontSize = 10, FontFamily = new FontFamily("Consolas"), Foreground = Brush(_pal.InkMuted) };
                _lblRxSpeed = new TextBlock { Text = "↓ 0 Кбит/с", FontSize = 15, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink), Margin = new Thickness(0, 6, 0, 0), FontFamily = new FontFamily("Consolas") };
                _lblTxSpeed = new TextBlock { Text = "↑ 0 Кбит/с", FontSize = 12, Foreground = Brush(_pal.InkMuted), Margin = new Thickness(0, 2, 0, 0), FontFamily = new FontFamily("Consolas") };
                sc.Children.Add(_lblSessionHeader);
                sc.Children.Add(_lblRxSpeed);
                sc.Children.Add(_lblTxSpeed);
                speedCard.Child = sc;
                Grid.SetColumn(speedCard, 0);

                var pingCard = Card(22, _pal.SurfaceLow);
                pingCard.Cursor = Cursors.Hand;
                var pc = new StackPanel();
                pc.Children.Add(new TextBlock { Text = "ЗАДЕРЖКА", FontSize = 10, FontFamily = new FontFamily("Consolas"), Foreground = Brush(_pal.InkMuted) });
                pc.Children.Add(new TextBlock { Text = node.LastLatencyMs.HasValue ? node.LastLatencyMs + " мс" : "Замерить", FontSize = 17, FontWeight = FontWeights.Bold, Foreground = Brush(_pal.Accent), Margin = new Thickness(0, 6, 0, 0), FontFamily = new FontFamily("Consolas") });
                pc.Children.Add(new TextBlock { Text = "Нажмите для теста", FontSize = 12, Foreground = Brush(_pal.InkMuted), Margin = new Thickness(0, 2, 0, 0) });
                pingCard.Child = pc;
                pingCard.MouseLeftButtonUp += async (s, e) => await PingNodeAsync(node);
                Grid.SetColumn(pingCard, 2);

                row.Children.Add(speedCard);
                row.Children.Add(pingCard);
                stack.Children.Add(row);

                // Pinned quick switcher (only when pinned > 1)
                var pinned = _state.Nodes.Where(x => x.IsPinned).ToList();
                if (pinned.Count > 1)
                {
                    var pinCard = Card(20, _pal.SurfaceLow);
                    pinCard.Margin = new Thickness(0, 0, 0, 14);
                    var pcol = new StackPanel();
                    pcol.Children.Add(new TextBlock { Text = "БЫСТРОЕ ПЕРЕКЛЮЧЕНИЕ", FontSize = 10, FontFamily = new FontFamily("Consolas"), Foreground = Brush(_pal.InkMuted), Margin = new Thickness(0, 0, 0, 6) });
                    foreach (var pn in pinned)
                    {
                        bool act = pn.Id == node.Id;
                        var pr = new DockPanel { Cursor = Cursors.Hand, Margin = new Thickness(0, 4, 0, 4) };
                        pr.Children.Add(new TextBlock { Text = pn.Name, FontSize = 13, Foreground = Brush(act ? _pal.Accent : _pal.Ink) });
                        var prRight = new TextBlock { Text = pn.LastLatencyMs.HasValue ? pn.LastLatencyMs + " мс" : pn.Protocol.ToString(), FontSize = 12, FontFamily = new FontFamily("Consolas"), Foreground = Brush(_pal.InkMuted) };
                        DockPanel.SetDock(prRight, Dock.Right);
                        pr.Children.Insert(0, prRight);
                        pr.MouseLeftButtonUp += (s, e) => SelectNode(pn.Id);
                        pcol.Children.Add(pr);
                    }
                    pinCard.Child = pcol;
                    stack.Children.Add(pinCard);
                }
            }

            // Single Concise Summary Card (exact match to Android TunnelScreen)
            var sumCard = Card(20, _pal.SurfaceLow);
            sumCard.Cursor = Cursors.Hand;
            sumCard.MouseLeftButtonUp += (s, e) => { _activeTab = 1; RenderCurrentTab(); };
            var sumDock = new DockPanel();
            var chev = IconPath(ClientyIconsWin.ChevronRight, _pal.InkMuted, 16, false);
            DockPanel.SetDock(chev, Dock.Right);
            var sumCol = new StackPanel();
            string modeLabel = _state.Settings.TunnelMode == WinTunnelMode.SystemProxy
                ? "Системный прокси :" + _state.Settings.MixedPort
                : (_state.Settings.TunnelMode == WinTunnelMode.TunWintun ? "Режим TUN (Wintun) · MTU " + _state.Settings.Mtu : "Локальный прокси :" + _state.Settings.MixedPort);
            sumCol.Children.Add(new TextBlock { Text = modeLabel, FontSize = 15, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink) });
            sumCol.Children.Add(new TextBlock { Text = string.Format("{0} · {1}", _state.Settings.DnsMode, _state.Settings.RoutingMode), FontSize = 12, Foreground = Brush(_pal.InkMuted), Margin = new Thickness(0, 2, 0, 0) });
            sumDock.Children.Add(chev);
            sumDock.Children.Add(sumCol);
            sumCard.Child = sumDock;
            stack.Children.Add(sumCard);

            UpdateTrafficLabels();
            return stack;
        }

        private void UpdateTrafficLabels()
        {
            if (_lblRxSpeed != null) _lblRxSpeed.Text = "↓ " + FormatSpeed(_core.RxPerSec);
            if (_lblTxSpeed != null) _lblTxSpeed.Text = "↑ " + FormatSpeed(_core.TxPerSec);
            if (_lblSessionHeader != null)
            {
                if (_core.IsRunning && _core.ConnectedSince.HasValue)
                {
                    var d = DateTime.Now - _core.ConnectedSince.Value;
                    _lblSessionHeader.Text = string.Format("СЕССИЯ · {0:00}:{1:00}:{2:00}", (int)d.TotalHours, d.Minutes, d.Seconds);
                }
                else _lblSessionHeader.Text = "СКОРОСТЬ";
            }
        }

        // ==================== 2. NODES SCREEN ====================
        private UIElement BuildNodesPage()
        {
            var stack = new StackPanel();

            var hdr = new DockPanel { Margin = new Thickness(0, 0, 0, 14) };
            var left = new StackPanel();
            left.Children.Add(new TextBlock { Text = "Узлы", FontSize = 30, FontWeight = FontWeights.Bold, Foreground = Brush(_pal.Ink) });
            if (_state.Nodes.Count > 0 || _state.Subscriptions.Count > 0)
            {
                left.Children.Add(new TextBlock { Text = string.Format("Подписок: {0} · Узлов: {1}", _state.Subscriptions.Count, _state.Nodes.Count), FontSize = 12, Foreground = Brush(_pal.InkMuted) });
            }

            var btns = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right, VerticalAlignment = VerticalAlignment.Center };
            var subPill = ActionBtn("Добавить URL", false, OpenSubscriptionsDialog);
            var clipBtn = TonalIconButton(ClientyIconsWin.Clipboard, OpenImportDialog);
            clipBtn.Margin = new Thickness(8, 0, 8, 0);
            var addBtn = FilledIconButton(ClientyIconsWin.Plus, () => OpenNodeEditor(new VpnNode { Name = "Новый узел", Host = "", Port = 443 }));

            btns.Children.Add(subPill);
            btns.Children.Add(clipBtn);
            btns.Children.Add(addBtn);
            DockPanel.SetDock(btns, Dock.Right);
            hdr.Children.Add(left);
            hdr.Children.Add(btns);
            stack.Children.Add(hdr);

            if (_state.Nodes.Count == 0 && _state.Subscriptions.Count == 0)
            {
                var empty = Card(28, _pal.SurfaceLow);
                empty.Margin = new Thickness(0, 24, 0, 20);
                var ec = new StackPanel { Margin = new Thickness(4) };
                ec.Children.Add(new TextBlock { Text = "Список узлов пуст", FontSize = 20, FontWeight = FontWeights.Bold, Foreground = Brush(_pal.Ink) });
                ec.Children.Add(new TextBlock { Text = "Добавьте подписку или отдельный профиль. Поддерживаются VLESS, VMess, Trojan, Shadowsocks, Hysteria 2, TUIC v5, WireGuard, SSH и SOCKS5.", FontSize = 13, Foreground = Brush(_pal.InkMuted), TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 8, 0, 16) });
                var b1 = ActionBtn("Добавить подписку (URL)", true, OpenSubscriptionsDialog, ClientyIconsWin.Clipboard);
                b1.Margin = new Thickness(0, 0, 0, 10);
                var b2 = ActionBtn("Вставить ссылку / буфер", false, OpenImportDialog);
                ec.Children.Add(b1);
                ec.Children.Add(b2);
                empty.Child = ec;
                stack.Children.Add(empty);
            }
            else
            {
                if (_state.Nodes.Count > 3)
                {
                    var searchRow = new Grid { Margin = new Thickness(0, 0, 0, 10) };
                    searchRow.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                    searchRow.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(8) });
                    searchRow.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

                    var sb = new TextBox { Text = _nodeSearchQuery, Padding = new Thickness(12, 10, 12, 10), FontSize = 13, Background = Brush(_pal.SurfaceLow), Foreground = Brush(_pal.Ink), BorderBrush = Brush(_pal.Hairline) };
                    sb.TextChanged += (s, e) => { _nodeSearchQuery = sb.Text; RenderCurrentTab(); };
                    Grid.SetColumn(sb, 0);

                    var pingAll = ActionBtn("Пинг", false, async () =>
                    {
                        foreach (var n in _state.Nodes.ToList())
                        {
                            n.LastLatencyMs = await CoreManager.MeasureTcpLatencyAsync(n.Host, n.Port, 1800);
                        }
                        StateStorage.Save(_state);
                        RenderCurrentTab();
                    }, ClientyIconsWin.Refresh);
                    Grid.SetColumn(pingAll, 2);

                    searchRow.Children.Add(sb);
                    searchRow.Children.Add(pingAll);
                    stack.Children.Add(searchRow);
                }

                var protos = _state.Nodes.Select(n => n.Protocol).Distinct().ToList();
                if (protos.Count > 1)
                {
                    var chipWrap = new WrapPanel { Margin = new Thickness(0, 0, 0, 10) };
                    chipWrap.Children.Add(FilterChipBtn("Все", _protocolFilter == null, () => { _protocolFilter = null; RenderCurrentTab(); }));
                    foreach (var p in protos)
                    {
                        var pr = p;
                        chipWrap.Children.Add(FilterChipBtn(pr.ToString(), _protocolFilter == pr, () => { _protocolFilter = pr; RenderCurrentTab(); }));
                    }
                    stack.Children.Add(chipWrap);
                }

                var filtered = _state.Nodes.Where(n =>
                    (_protocolFilter == null || n.Protocol == _protocolFilter.Value) &&
                    (string.IsNullOrWhiteSpace(_nodeSearchQuery) ||
                     n.Name.IndexOf(_nodeSearchQuery, StringComparison.OrdinalIgnoreCase) >= 0 ||
                     n.Host.IndexOf(_nodeSearchQuery, StringComparison.OrdinalIgnoreCase) >= 0)
                ).ToList();

                foreach (var sub in _state.Subscriptions)
                {
                    var subNodes = filtered.Where(n => n.SubscriptionId == sub.Id).ToList();
                    if (subNodes.Count > 0 || (_protocolFilter == null && string.IsNullOrWhiteSpace(_nodeSearchQuery)))
                        stack.Children.Add(BuildFolderCard("sub:" + sub.Id, sub.Name, sub, subNodes));
                }

                var knownIds = new HashSet<string>(_state.Subscriptions.Select(s => s.Id));
                var locals = filtered.Where(n => string.IsNullOrEmpty(n.SubscriptionId) || !knownIds.Contains(n.SubscriptionId)).ToList();
                if (locals.Count > 0)
                    stack.Children.Add(BuildFolderCard("local", "Локальные профили", null, locals));
            }

            // Bottom Buy VPN CTA (exact match to Android NodesScreen)
            var botCard = Card(22, _pal.Surface);
            botCard.Margin = new Thickness(0, 10, 0, 0);
            var botDock = new DockPanel();
            var botLeft = new StackPanel { VerticalAlignment = VerticalAlignment.Center };
            botLeft.Children.Add(new TextBlock { Text = "Нет VPN?", FontSize = 15, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink) });
            botLeft.Children.Add(new TextBlock { Text = "Купи в t.me/vpnarbuzbot", FontSize = 12, Foreground = Brush(_pal.InkMuted) });
            var buyBtn = ActionBtn("Купить", true, () => Process.Start(new ProcessStartInfo("https://t.me/vpnarbuzbot") { UseShellExecute = true }), ClientyIconsWin.ExternalLink);
            buyBtn.VerticalAlignment = VerticalAlignment.Center;
            DockPanel.SetDock(buyBtn, Dock.Right);
            botDock.Children.Add(botLeft);
            botDock.Children.Add(buyBtn);
            botCard.Child = botDock;
            stack.Children.Add(botCard);

            return stack;
        }

        private Border BuildFolderCard(string key, string title, VpnSubscription sub, List<VpnNode> items)
        {
            bool expanded = !_expandedFolders.ContainsKey(key) || _expandedFolders[key];
            var card = Card(24, _pal.SurfaceLow);
            card.Margin = new Thickness(0, 0, 0, 12);
            var col = new StackPanel();

            var hdr = new DockPanel { Cursor = Cursors.Hand };
            var folderIcon = new Border
            {
                Width = 38, Height = 38, CornerRadius = new CornerRadius(12),
                VerticalAlignment = VerticalAlignment.Center,
                Background = _pal.SoftContainerBrush(),
                Child = IconPath(ClientyIconsWin.Folder, _pal.OnSecondaryContainer, 18, false)
            };
            DockPanel.SetDock(folderIcon, Dock.Left);

            var rightBtns = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right, VerticalAlignment = VerticalAlignment.Center };
            if (sub != null)
            {
                var refBtn = TonalIconButton(ClientyIconsWin.Refresh, async () => await RefreshSubscriptionAsync(sub));
                refBtn.Width = 34; refBtn.Height = 34;
                refBtn.Margin = new Thickness(0, 0, 8, 0);
                rightBtns.Children.Add(refBtn);
            }
            rightBtns.Children.Add(new TextBlock
            {
                Text = expanded ? "Скрыть" : "Открыть",
                FontSize = 12, FontWeight = FontWeights.SemiBold,
                Foreground = Brush(_pal.Accent),
                VerticalAlignment = VerticalAlignment.Center
            });
            DockPanel.SetDock(rightBtns, Dock.Right);

            var infoCol = new StackPanel { Margin = new Thickness(12, 0, 10, 0), VerticalAlignment = VerticalAlignment.Center };
            infoCol.Children.Add(new TextBlock { Text = title, FontSize = 16, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink), TextWrapping = TextWrapping.Wrap });
            string quota = (sub != null && sub.TotalBytes.HasValue && sub.TotalBytes.Value > 0)
                ? string.Format(" · {0} / {1}", FormatBytes((sub.UploadBytes ?? 0) + (sub.DownloadBytes ?? 0)), FormatBytes(sub.TotalBytes.Value))
                : "";
            infoCol.Children.Add(new TextBlock { Text = string.Format("Серверов: {0}{1}", items.Count, quota), FontSize = 12, Foreground = Brush(_pal.InkMuted) });

            hdr.Children.Add(folderIcon);
            hdr.Children.Add(rightBtns);
            hdr.Children.Add(infoCol);
            hdr.MouseLeftButtonUp += (s, e) => { _expandedFolders[key] = !expanded; RenderCurrentTab(); };
            if (sub != null) AttachManagementMenu(hdr, () => SubscriptionMenu(sub));
            col.Children.Add(hdr);

            if (expanded && items.Count > 0)
            {
                col.Children.Add(new Border { Height = 1, Background = Brush(_pal.Hairline), Margin = new Thickness(0, 12, 0, 8) });
                foreach (var node in items)
                {
                    bool sel = node.Id == _state.SelectedNodeId;
                    var rowCard = new Border
                    {
                        CornerRadius = new CornerRadius(18),
                        Background = Brush(sel ? _pal.PrimaryContainer : _pal.Surface),
                        BorderBrush = sel ? Brush(_pal.Accent) : WpfBrushes.Transparent,
                        BorderThickness = new Thickness(sel ? 1 : 0),
                        Padding = new Thickness(14, _state.Settings.CompactNodeList ? 10 : 12, 14, _state.Settings.CompactNodeList ? 10 : 12),
                        Margin = new Thickness(0, 4, 0, 4),
                        Cursor = Cursors.Hand
                    };
                    var rd = new DockPanel();
                    var cc = new Border
                    {
                        Width = 34, Height = 34, CornerRadius = new CornerRadius(10),
                        Background = Brush(sel ? _pal.Accent : _pal.SurfaceHigh),
                        Child = new TextBlock { Text = node.CountryCode, FontSize = 11, FontWeight = FontWeights.Bold, Foreground = Brush(sel ? _pal.OnAccent : _pal.InkMuted), HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center }
                    };
                    DockPanel.SetDock(cc, Dock.Left);

                    var rActs = new StackPanel { HorizontalAlignment = HorizontalAlignment.Right, VerticalAlignment = VerticalAlignment.Center };
                    var pingLbl = new TextBlock
                    {
                        Text = node.LastLatencyMs.HasValue ? node.LastLatencyMs + " мс" : "Пинг",
                        FontSize = 12, FontWeight = FontWeights.SemiBold, FontFamily = new FontFamily("Consolas"),
                        Foreground = Brush(_pal.Accent), HorizontalAlignment = HorizontalAlignment.Right
                    };
                    pingLbl.MouseLeftButtonUp += async (s, e) => { e.Handled = true; await PingNodeAsync(node); };

                    var optLbl = new TextBlock
                    {
                        Text = "Опции",
                        FontSize = 11, Foreground = Brush(_pal.InkMuted),
                        HorizontalAlignment = HorizontalAlignment.Right,
                        Margin = new Thickness(0, 4, 0, 0)
                    };
                    optLbl.MouseLeftButtonUp += (s, e) => { e.Handled = true; OpenNodeOptionsMenu(node); };
                    rActs.Children.Add(pingLbl);
                    rActs.Children.Add(optLbl);
                    DockPanel.SetDock(rActs, Dock.Right);

                    var nInfo = new StackPanel { Margin = new Thickness(10, 0, 10, 0), VerticalAlignment = VerticalAlignment.Center };
                    nInfo.Children.Add(new TextBlock { Text = node.Name, FontSize = 14, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink), TextWrapping = TextWrapping.Wrap });
                    nInfo.Children.Add(new TextBlock { Text = string.Format("{0} · {1}:{2}", node.Protocol, node.Host, node.Port), FontSize = 11, Foreground = Brush(_pal.InkMuted) });

                    rd.Children.Add(cc);
                    rd.Children.Add(rActs);
                    rd.Children.Add(nInfo);
                    rowCard.Child = rd;
                    rowCard.MouseLeftButtonUp += (s, e) => SelectNode(node.Id);
                    AttachManagementMenu(rowCard, () =>
                    {
                        var menu = new ContextMenu();
                        AddMenuItem(menu, node.IsPinned ? "Открепить" : "Закрепить", () => {
                            node.IsPinned = !node.IsPinned; StateStorage.Save(_state); RenderCurrentTab();
                        });
                        AddMenuItem(menu, "Проверить задержку", async () => await PingNodeAsync(node));
                        AddMenuItem(menu, "Редактировать", () => OpenNodeEditor(node));
                        AddMenuItem(menu, "Копировать профиль", () => System.Windows.Clipboard.SetText(UriConfigParser.ExportToUri(node)));
                        AddMenuItem(menu, "Удалить профиль", () => {
                            if (MessageBox.Show(this, "Удалить профиль?", "Профиль", MessageBoxButton.YesNo) != MessageBoxResult.Yes) return;
                            _state.Nodes.RemoveAll(x => x.Id == node.Id);
                            if (_state.SelectedNodeId == node.Id) _state.SelectedNodeId = _state.Nodes.Select(x => x.Id).FirstOrDefault() ?? "";
                            StateStorage.Save(_state); RenderCurrentTab();
                        });
                        return menu;
                    });
                    col.Children.Add(rowCard);
                }
            }
            card.Child = col;
            return card;
        }

        // ==================== 3. ROUTING & DNS SCREEN ====================
        private UIElement BuildRoutingPage()
        {
            var stack = new StackPanel();
            stack.Children.Add(new TextBlock { Text = "ПОЛИТИКА ТРАФИКА", FontSize = 11, FontFamily = new FontFamily("Consolas"), Foreground = Brush(_pal.Accent) });
            stack.Children.Add(new TextBlock { Text = "Маршруты и DNS", FontSize = 30, FontWeight = FontWeights.Bold, Foreground = Brush(_pal.Ink), Margin = new Thickness(0, 2, 0, 14) });

            // Segmented control (exact 3-part Android SegmentedButtonRow)
            var segHost = new Border { CornerRadius = new CornerRadius(14), BorderBrush = Brush(_pal.Hairline), BorderThickness = new Thickness(1), Margin = new Thickness(0, 0, 0, 14) };
            var segGrid = new Grid();
            for (int i = 0; i < 3; i++) segGrid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
            var segTitles = new[] { "Маршруты", "Правила", "DNS" };
            for (int i = 0; i < 3; i++)
            {
                int idx = i;
                bool sel = _routingSubTab == idx;
                var segBtn = new Border
                {
                    Background = Brush(sel ? _pal.SecondaryContainer : _pal.Bg),
                    Padding = new Thickness(8, 10, 8, 10),
                    CornerRadius = new CornerRadius(idx == 0 ? 13 : 0, idx == 2 ? 13 : 0, idx == 2 ? 13 : 0, idx == 0 ? 13 : 0),
                    Cursor = Cursors.Hand,
                    Child = new TextBlock { Text = segTitles[idx], FontSize = 12, FontWeight = FontWeights.SemiBold, Foreground = Brush(sel ? _pal.OnSecondaryContainer : _pal.InkMuted), HorizontalAlignment = HorizontalAlignment.Center }
                };
                segBtn.MouseLeftButtonUp += (s, e) => { _routingSubTab = idx; RenderCurrentTab(); };
                Grid.SetColumn(segBtn, idx);
                segGrid.Children.Add(segBtn);
            }
            segHost.Child = segGrid;
            stack.Children.Add(segHost);

            if (_routingSubTab == 0)
            {
                var rCard = Card(24, _pal.SurfaceLow);
                var rc = new StackPanel();
                var modes = new[]
                {
                    Tuple.Create(RoutingMode.Global, "Весь трафик в туннель", "Все внешние запросы направляются через узел"),
                    Tuple.Create(RoutingMode.BypassLanAndRu, "Обход локальных и RU-сетей", "Прямой доступ к LAN и российским подсетям"),
                    Tuple.Create(RoutingMode.BypassPrivateOnly, "Обход только LAN", "Только локальные диапазоны идут напрямую"),
                    Tuple.Create(RoutingMode.RuleBased, "По пользовательским правилам", "Маршрутизация строго по таблице правил")
                };
                for (int i = 0; i < modes.Length; i++)
                {
                    var m = modes[i];
                    rc.Children.Add(MaterialRadioRow(m.Item2, m.Item3, _state.Settings.RoutingMode == m.Item1, () =>
                    {
                        _state.Settings.RoutingMode = m.Item1;
                        StateStorage.Save(_state);
                        RenderCurrentTab();
                    }));
                    if (i < modes.Length - 1) rc.Children.Add(Hairline());
                }
                rCard.Child = rc;
                stack.Children.Add(rCard);
            }
            else if (_routingSubTab == 1)
            {
                stack.Children.Add(new TextBlock { Text = "Первое совпавшее правило имеет приоритет. После изменений переподключите туннель.", TextWrapping = TextWrapping.Wrap, Foreground = Brush(_pal.InkMuted) });
                var grid = new Grid();
                var actions = new[] { RuleAction.DIRECT, RuleAction.PROXY, RuleAction.BLOCK };
                var titles = new[] { "Напрямую", "Прокси", "Блокировать" };
                for (int i = 0; i < 3; i++)
                {
                    grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                    var action = actions[i];
                    var col = new StackPanel { Margin = new Thickness(4) };
                    col.Children.Add(new TextBlock { Text = titles[i], FontWeight = FontWeights.Bold, Foreground = Brush(_pal.Ink), TextWrapping = TextWrapping.Wrap });
                    col.Children.Add(ActionBtn("+ Правило", true, () => OpenAddRuleDialog(action)));
                    foreach (var rule in _state.Settings.CustomRules.Where(r => r.Action == action).ToList())
                    {
                        var card = Card(10, _pal.SurfaceLow);
                        card.Margin = new Thickness(0, 8, 0, 0);
                        var body = new StackPanel();
                        body.Children.Add(new TextBlock { Text = rule.Pattern, TextWrapping = TextWrapping.Wrap, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink) });
                        body.Children.Add(new TextBlock { Text = rule.MatchType.ToString(), Foreground = Brush(_pal.InkMuted), FontSize = 11 });
                        body.Children.Add(new TextBlock { Text = "Приоритет " + (_state.Settings.CustomRules.IndexOf(rule) + 1), Foreground = Brush(_pal.InkMuted), FontSize = 11 });
                        body.Children.Add(MaterialSwitch(rule.Enabled, v => { rule.Enabled = v; StateStorage.Save(_state); }));
                        var priority = new StackPanel { Orientation = Orientation.Horizontal };
                        foreach (int direction in new[] { -1, 1 })
                        {
                            int delta = direction;
                            var move = new TextBlock { Text = delta < 0 ? "↑  " : "↓  ", Cursor = Cursors.Hand, Foreground = Brush(_pal.Accent), FontSize = 18 };
                            move.MouseLeftButtonUp += (sender, e) => {
                                var list = _state.Settings.CustomRules;
                                int from = list.IndexOf(rule), to = from + delta;
                                if (to < 0 || to >= list.Count) return;
                                list.RemoveAt(from); list.Insert(to, rule); StateStorage.Save(_state); RenderCurrentTab();
                            };
                            priority.Children.Add(move);
                        }
                        body.Children.Add(priority);
                        var edit = new TextBlock { Text = "Изменить", Cursor = Cursors.Hand, Foreground = Brush(_pal.Accent) };
                        edit.MouseLeftButtonUp += (sender, e) => OpenAddRuleDialog(action, rule);
                        body.Children.Add(edit);
                        var del = new TextBlock { Text = "Удалить", Cursor = Cursors.Hand, Foreground = Brush(_pal.Error) };
                        del.MouseLeftButtonUp += (sender, e) => { _state.Settings.CustomRules.Remove(rule); StateStorage.Save(_state); RenderCurrentTab(); };
                        body.Children.Add(del); card.Child = body; col.Children.Add(card);
                    }
                    Grid.SetColumn(col, i); grid.Children.Add(col);
                }
                stack.Children.Add(grid);
            }
            else
            {
                var dnsCard = Card(24, _pal.SurfaceLow);
                var dc = new StackPanel();
                foreach (DnsMode dm in Enum.GetValues(typeof(DnsMode)))
                {
                    dc.Children.Add(MaterialRadioRow(dm.ToString(), "", _state.Settings.DnsMode == dm, () => { _state.Settings.DnsMode = dm; StateStorage.Save(_state); RenderCurrentTab(); }));
                }
                dnsCard.Child = dc;
                stack.Children.Add(dnsCard);

                var ncsiRow = new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 10, 0, 0) };
                ncsiRow.Children.Add(MaterialSwitch(_state.Settings.WindowsConnectivityChecksDirect, v => { _state.Settings.WindowsConnectivityChecksDirect = v; StateStorage.Save(_state); }));
                ncsiRow.Children.Add(new TextBlock { Text = "Проверки интернета Windows напрямую", Foreground = Brush(_pal.Ink), VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(8,0,0,0) });
                stack.Children.Add(ncsiRow);
                var boxCard = Card(20, _pal.SurfaceLow);
                boxCard.Margin = new Thickness(0, 12, 0, 0);
                var bc = new StackPanel();
                var dnsBox = new TextBox { Text = _state.Settings.PrimaryDns, Padding = new Thickness(10, 8, 10, 8), Margin = new Thickness(0, 4, 0, 10) };
                var fbBox = new TextBox { Text = _state.Settings.FallbackDns, Padding = new Thickness(10, 8, 10, 8), Margin = new Thickness(0, 4, 0, 10) };
                bc.Children.Add(new TextBlock { Text = "Основной DNS", FontSize = 12, Foreground = Brush(_pal.InkMuted) });
                bc.Children.Add(dnsBox);
                bc.Children.Add(new TextBlock { Text = "Резервный IP DNS", FontSize = 12, Foreground = Brush(_pal.InkMuted) });
                bc.Children.Add(fbBox);

                var presets = new WrapPanel { Margin = new Thickness(0, 0, 0, 10) };
                presets.Children.Add(FilterChipBtn("Quad9", _state.Settings.PrimaryDns == "dns.quad9.net", () => { dnsBox.Text = "dns.quad9.net"; }));
                presets.Children.Add(FilterChipBtn("Cloudflare", _state.Settings.PrimaryDns == "cloudflare-dns.com", () => { dnsBox.Text = "cloudflare-dns.com"; }));
                presets.Children.Add(FilterChipBtn("AdGuard", _state.Settings.PrimaryDns == "dns.adguard-dns.com", () => { dnsBox.Text = "dns.adguard-dns.com"; }));
                bc.Children.Add(presets);

                bc.Children.Add(ActionBtn("Сохранить DNS", true, () =>
                {
                    _state.Settings.PrimaryDns = dnsBox.Text.Trim();
                    _state.Settings.FallbackDns = fbBox.Text.Trim();
                    StateStorage.Save(_state);
                    ShowBanner("Настройки DNS сохранены");
                }));
                boxCard.Child = bc;
                stack.Children.Add(boxCard);
            }
            return stack;
        }

        // ==================== 4. SETTINGS SCREEN ====================
        private UIElement BuildSettingsPage()
        {
            var stack = new StackPanel();
            if (_settingsCat == "root")
            {
                stack.Children.Add(CategoryCard(ClientyIconsWin.Clipboard, "ID устройства (HWID)", "Передаётся серверу подписки для учёта лимита устройств. Нажмите, чтобы скопировать.", () => { Clipboard.SetText(DeviceIdentity.Hwid); ShowBanner("HWID скопирован"); }));
                stack.Children.Add(new TextBlock { Text = "Настройки", FontSize = 30, FontWeight = FontWeights.Bold, Foreground = Brush(_pal.Ink), Margin = new Thickness(0, 0, 0, 16) });
                stack.Children.Add(CategoryCard(ClientyIconsWin.TunnelSwitch, "Фон и туннель", WinPalette.TunnelModeRu(_state.Settings.TunnelMode) + (_state.Settings.MinimizeToTrayOnClose ? " · Трей" : ""), () => { _settingsCat = "tunnel"; RenderCurrentTab(); }));
                stack.Children.Add(CategoryCard(ClientyIconsWin.Nodes, "Сеть и пакеты", string.Format("MTU {0} · Mux {1}", _state.Settings.Mtu, _state.Settings.MuxEnabled ? "вкл." : "выкл."), () => { _settingsCat = "net"; RenderCurrentTab(); }));
                stack.Children.Add(CategoryCard(ClientyIconsWin.Palette, "Оформление", string.Format("{0} · {1}", WinPalette.ThemeNameRu(_state.Settings.ThemeMode), WinPalette.GradientNameRu(_state.Settings.GradientPreset)), () => { _settingsCat = "ui"; RenderCurrentTab(); }));
                stack.Children.Add(CategoryCard(ClientyIconsWin.Refresh, "Обновление приложения", _pendingUpdate == null ? "Версия " + AppUpdater.CurrentVersion + " · проверить обновления" : "Готово к установке: " + _pendingUpdate.Version, () => CheckApplicationUpdate(true)));
                stack.Children.Add(SettingToggleRow(ClientyIconsWin.Refresh, "Автообновление приложения", "Проверять GitHub и загружать обновления автоматически", _state.Settings.AutoUpdateApplication, v => { _state.Settings.AutoUpdateApplication = v; StateStorage.Save(_state); if (v) CheckApplicationUpdate(false); }));
                stack.Children.Add(CategoryCard(ClientyIconsWin.Logs, "Журнал ядра", "События sing-box, пинга и диагностики", () => { _activeTab = 4; RenderCurrentTab(); }));
                stack.Children.Add(CategoryCard(ClientyIconsWin.ExternalLink, "Повышение прав (для TUN Wintun)", CoreManager.IsAdministrator() ? "Запущено от администратора" : "Перезапустить как администратор", () =>
                {
                    if (!CoreManager.IsAdministrator())
                    {
                        try
                        {
                            StateStorage.Save(_state);
                            _core.Stop();
                            Process.Start(new ProcessStartInfo(Process.GetCurrentProcess().MainModule.FileName) { Verb = "runas", Arguments = "--replace " + Process.GetCurrentProcess().Id, UseShellExecute = true });
                            _forceExit = true;
                            DisposeTray();
                            Application.Current.Shutdown();
                        }
                        catch (Exception ex)
                        {
                            ShowBanner("Запрос прав администратора отменён: " + ex.Message);
                        }
                    }
                    else ShowBanner("Уже запущено с правами администратора");
                }));
                return stack;
            }

            var backRow = new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 0, 0, 16), VerticalAlignment = VerticalAlignment.Center };
            backRow.Children.Add(TonalIconButton(ClientyIconsWin.ChevronLeft, () => { _settingsCat = "root"; RenderCurrentTab(); }));
            string catTitle = _settingsCat == "tunnel" ? "Фон и туннель" : (_settingsCat == "net" ? "Сеть и пакеты" : "Оформление");
            backRow.Children.Add(new TextBlock { Text = catTitle, FontSize = 24, FontWeight = FontWeights.Bold, Foreground = Brush(_pal.Ink), Margin = new Thickness(12, 0, 0, 0), VerticalAlignment = VerticalAlignment.Center });
            stack.Children.Add(backRow);

            var card = Card(24, _pal.SurfaceLow);
            var col = new StackPanel();
            if (_settingsCat == "tunnel")
            {
                col.Children.Add(SettingValueRow(ClientyIconsWin.TunnelSwitch, "Режим перехвата трафика", "Системный прокси не требует прав администратора; TUN перехватывает весь трафик", WinPalette.TunnelModeRu(_state.Settings.TunnelMode), () =>
                {
                    _state.Settings.TunnelMode = (WinTunnelMode)(((int)_state.Settings.TunnelMode + 1) % 3);
                    StateStorage.Save(_state); RenderCurrentTab();
                }));
                col.Children.Add(Hairline());
                col.Children.Add(SettingToggleRow(ClientyIconsWin.Lock, "Сворачивать в трей при закрытии", "Туннель продолжает работу в фоне", _state.Settings.MinimizeToTrayOnClose, v => { _state.Settings.MinimizeToTrayOnClose = v; StateStorage.Save(_state); }));
                col.Children.Add(Hairline());
                col.Children.Add(SettingToggleRow(ClientyIconsWin.Cpu, "Запускать вместе с Windows", "Автозапуск в свёрнутом виде в трей", _state.Settings.StartWithWindows, v => { _state.Settings.StartWithWindows = v; CoreManager.SetStartWithWindows(v); StateStorage.Save(_state); }));
                col.Children.Add(Hairline());
                col.Children.Add(SettingToggleRow(ClientyIconsWin.Refresh, "Автоподключение при запуске", "Сразу поднимать туннель после старта программы", _state.Settings.AutoConnectOnLaunch, v => { _state.Settings.AutoConnectOnLaunch = v; StateStorage.Save(_state); }));
            }
            else if (_settingsCat == "net")
            {
                col.Children.Add(SettingToggleRow(ClientyIconsWin.Routing, "Обход локальной сети (LAN)", "Прямой доступ к 192.168.0.0/16 и 10.0.0.0/8", _state.Settings.AllowLanBypass, v => { _state.Settings.AllowLanBypass = v; StateStorage.Save(_state); }));
                col.Children.Add(Hairline());
                col.Children.Add(SettingToggleRow(ClientyIconsWin.Dns, "Sniffing протоколов (SNI / HTTP)", "Определение домена для маршрутизации", _state.Settings.SniffingEnabled, v => { _state.Settings.SniffingEnabled = v; StateStorage.Save(_state); }));
                col.Children.Add(Hairline());
                col.Children.Add(SettingToggleRow(ClientyIconsWin.Nodes, "Мультиплексирование (Sing-Mux)", "Объединение потоков внутри одного соединения", _state.Settings.MuxEnabled, v => { _state.Settings.MuxEnabled = v; StateStorage.Save(_state); }));
                col.Children.Add(Hairline());
                col.Children.Add(SettingToggleRow(ClientyIconsWin.Cpu, "Стек IPv6", "Разрешить маршрутизацию IPv6", _state.Settings.Ipv6Enabled, v => { _state.Settings.Ipv6Enabled = v; StateStorage.Save(_state); }));
                col.Children.Add(Hairline());
                col.Children.Add(SettingToggleRow(ClientyIconsWin.Refresh, "Автообновление подписок", "Обновлять URL-подписки при запуске", _state.Settings.AutoUpdateSubscriptions, v => { _state.Settings.AutoUpdateSubscriptions = v; StateStorage.Save(_state); }));
            }
            else if (_settingsCat == "ui")
            {
                col.Children.Add(SettingValueRow(ClientyIconsWin.Palette, "Режим темы", "Системная, Светлая (#F8F7F4) или Тёмная (#141413)", WinPalette.ThemeNameRu(_state.Settings.ThemeMode), () =>
                {
                    _state.Settings.ThemeMode = (ThemeMode)(((int)_state.Settings.ThemeMode + 1) % 3);
                    StateStorage.Save(_state); ApplyPalette(); RenderCurrentTab();
                }));
                col.Children.Add(Hairline());
                col.Children.Add(SettingValueRow(ClientyIconsWin.Palette, "Акцентный цвет", "Для режимов «Динамический Material You» и «Без градиента»", WinPalette.AccentNameRu(_state.Settings.AccentChoice), () =>
                {
                    _state.Settings.AccentChoice = (AccentChoice)(((int)_state.Settings.AccentChoice + 1) % 4);
                    if (_state.Settings.GradientPreset != GradientPreset.None)
                        _state.Settings.GradientPreset = GradientPreset.Dynamic;
                    StateStorage.Save(_state); ApplyPalette(); RenderCurrentTab();
                }));
                col.Children.Add(Hairline());
                col.Children.Add(SettingToggleRow(ClientyIconsWin.Nodes, "Компактный список узлов", "Уменьшить отступы в карточках серверов", _state.Settings.CompactNodeList, v => { _state.Settings.CompactNodeList = v; StateStorage.Save(_state); }));

                card.Child = col;
                stack.Children.Add(card);

                stack.Children.Add(new TextBlock
                {
                    Text = "ГРАДИЕНТ MATERIAL YOU",
                    FontSize = 11, FontWeight = FontWeights.SemiBold,
                    FontFamily = new FontFamily("Consolas"),
                    Foreground = Brush(_pal.InkMuted),
                    Margin = new Thickness(4, 18, 0, 8)
                });

                var gradCard = Card(24, _pal.SurfaceLow);
                var gradCol = new StackPanel();
                var presets = new[]
                {
                    Tuple.Create(GradientPreset.Signature, "Фирменный Clienty You", "Тёплая терракота и персик"),
                    Tuple.Create(GradientPreset.Dynamic, "Динамический Material You", "Строится автоматически от выбранного акцента"),
                    Tuple.Create(GradientPreset.SageMint, "Шалфей · Мята", "Спокойный природный тональный переход"),
                    Tuple.Create(GradientPreset.CobaltMist, "Кобальт · Лазурь", "Холодный редакционный градиент"),
                    Tuple.Create(GradientPreset.WarmPlum, "Слива · Крем", "Мягкий пастельный тон с тёплым отливом"),
                    Tuple.Create(GradientPreset.None, "Без градиента", "Строгий однотонный фон и сплошные карточки")
                };

                for (int gi = 0; gi < presets.Length; gi++)
                {
                    if (gi > 0) gradCol.Children.Add(Hairline());
                    var gp = presets[gi].Item1;
                    var gpName = presets[gi].Item2;
                    var gpSub = presets[gi].Item3;
                    bool isSel = _state.Settings.GradientPreset == gp;
                    var previewPal = WinPalette.Build(_state.Settings.ThemeMode, _state.Settings.AccentChoice, gp);

                    var gRow = new DockPanel { Margin = new Thickness(0, 8, 0, 8), Cursor = Cursors.Hand };
                    gRow.MouseLeftButtonUp += (s, e) =>
                    {
                        _state.Settings.GradientPreset = gp;
                        StateStorage.Save(_state);
                        ApplyPalette();
                        RenderCurrentTab();
                    };

                    var swatch = new Border
                    {
                        Width = 44, Height = 44, CornerRadius = new CornerRadius(14),
                        Background = gp == GradientPreset.None ? Brush(previewPal.Bg) : previewPal.HeroBrush(false),
                        BorderBrush = Brush(isSel ? _pal.Accent : _pal.Hairline),
                        BorderThickness = new Thickness(isSel ? 2 : 1),
                        VerticalAlignment = VerticalAlignment.Center
                    };
                    DockPanel.SetDock(swatch, Dock.Left);

                    var radio = new Border
                    {
                        Width = 20, Height = 20, CornerRadius = new CornerRadius(10),
                        BorderBrush = Brush(isSel ? _pal.Accent : _pal.InkMuted),
                        BorderThickness = new Thickness(2),
                        VerticalAlignment = VerticalAlignment.Center,
                        Child = isSel ? new Ellipse { Width = 10, Height = 10, Fill = Brush(_pal.Accent) } : null
                    };
                    DockPanel.SetDock(radio, Dock.Right);

                    var info = new StackPanel { Margin = new Thickness(12, 0, 10, 0), VerticalAlignment = VerticalAlignment.Center };
                    info.Children.Add(new TextBlock { Text = gpName, FontSize = 14, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink) });
                    info.Children.Add(new TextBlock { Text = gpSub, FontSize = 11, Foreground = Brush(_pal.InkMuted), TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 2, 0, 0) });

                    gRow.Children.Add(swatch);
                    gRow.Children.Add(radio);
                    gRow.Children.Add(info);
                    gradCol.Children.Add(gRow);
                }

                gradCard.Child = gradCol;
                stack.Children.Add(gradCard);
                return stack;
            }
            card.Child = col;
            stack.Children.Add(card);
            return stack;
        }

        // ==================== 5. LOGS SCREEN ====================
        private UIElement BuildLogsPage()
        {
            var stack = new StackPanel();
            var hdr = new DockPanel { Margin = new Thickness(0, 0, 0, 12) };
            var left = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
            left.Children.Add(TonalIconButton(ClientyIconsWin.ChevronLeft, () => { _activeTab = 0; RenderCurrentTab(); }));
            left.Children.Add(new TextBlock { Text = "Журнал диагностики", FontSize = 24, FontWeight = FontWeights.Bold, Foreground = Brush(_pal.Ink), Margin = new Thickness(12, 0, 0, 0), VerticalAlignment = VerticalAlignment.Center });

            var right = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right };
            var copyBtn = TonalIconButton(ClientyIconsWin.Clipboard, () =>
            {
                try { System.Windows.Clipboard.SetText(_core.BuildDiagnosticReport()); ShowBanner("Отчёт диагностики скопирован"); }
                catch (Exception ex) { ShowBanner("Не удалось скопировать отчёт: " + ex.Message); }
            });
            copyBtn.Margin = new Thickness(0, 0, 8, 0);
            var clrBtn = ActionBtn("Очистить", false, () => { _core.ClearLogs(); RenderCurrentTab(); });
            right.Children.Add(copyBtn);
            right.Children.Add(clrBtn);
            DockPanel.SetDock(right, Dock.Right);
            hdr.Children.Add(left);
            hdr.Children.Add(right);
            stack.Children.Add(hdr);
            var export = ActionBtn("Сохранить отчёт диагностики", false, () => {
                try {
                    var dialog = new Microsoft.Win32.SaveFileDialog { Filter = "Текстовый файл (*.txt)|*.txt", FileName = "ClientyYou-diagnostics-" + DateTime.Now.ToString("yyyyMMdd-HHmmss") + ".txt" };
                    if (dialog.ShowDialog() == true) {
                        System.IO.File.WriteAllText(dialog.FileName, _core.BuildDiagnosticReport(), new System.Text.UTF8Encoding(false));
                        ShowBanner("Отчёт сохранён");
                    }
                } catch (Exception ex) { ShowBanner("Не удалось сохранить отчёт: " + ex.Message); }
            });
            export.Margin = new Thickness(0, 0, 0, 8);
            stack.Children.Add(export);
            stack.Children.Add(new TextBlock { Text = "Отчёт содержит события приложения и службы. Для доступа к журналу службы запустите приложение от администратора.", FontSize = 12, TextWrapping = TextWrapping.Wrap, Foreground = Brush(_pal.InkMuted), Margin = new Thickness(0, 0, 0, 10) });
            stack.Children.Add(new TextBlock { Text = "Файл журнала: " + DiagnosticLog.DirectoryPath, FontSize = 12, TextWrapping = TextWrapping.Wrap, Foreground = Brush(_pal.InkMuted), Margin = new Thickness(0, 0, 0, 10) });

            var chips = new WrapPanel { Margin = new Thickness(0, 0, 0, 10) };
            chips.Children.Add(FilterChipBtn("Все", _logFilter == null, () => { _logFilter = null; RenderCurrentTab(); }));
            chips.Children.Add(FilterChipBtn("INFO", _logFilter == "INFO", () => { _logFilter = "INFO"; RenderCurrentTab(); }));
            chips.Children.Add(FilterChipBtn("WARN", _logFilter == "WARN", () => { _logFilter = "WARN"; RenderCurrentTab(); }));
            stack.Children.Add(chips);

            var logs = _core.GetLogsSnapshot().Where(l => _logFilter == null || l.Level == _logFilter).Reverse().Take(120).ToList();
            foreach (var l in logs)
            {
                var lc = Card(16, _pal.SurfaceLow);
                lc.Padding = new Thickness(14, 10, 14, 10);
                lc.Margin = new Thickness(0, 0, 0, 8);
                var col = new StackPanel();
                var meta = new DockPanel();
                meta.Children.Add(new TextBlock { Text = l.Timestamp + " · " + l.Tag, FontSize = 10, FontFamily = new FontFamily("Consolas"), Foreground = Brush(_pal.InkMuted) });
                var lvl = new TextBlock { Text = l.Level, FontSize = 10, FontFamily = new FontFamily("Consolas"), Foreground = Brush(l.Level == "WARN" ? _pal.Warning : _pal.Accent) };
                DockPanel.SetDock(lvl, Dock.Right);
                meta.Children.Insert(0, lvl);
                col.Children.Add(meta);
                col.Children.Add(new TextBlock { Text = l.Message, FontSize = 12, FontFamily = new FontFamily("Consolas"), Foreground = Brush(_pal.Ink), TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 3, 0, 0) });
                lc.Child = col;
                stack.Children.Add(lc);
            }
            return stack;
        }

        // ==================== ACTIONS & DIALOGS ====================
        private async void ToggleConnection()
        {
            if (_connectionBusy) return;
            if (_core.IsRunning)
            {
                await RunConnectionOperationAsync(null, true);
                return;
            }
            var node = GetSelectedNode();
            if (node == null) { ShowBanner("Сначала добавьте профиль во вкладке «Узлы»"); return; }

            if ((_state.Settings.TunnelMode == WinTunnelMode.TunWintun || node.Protocol == ProtocolType.AmneziaWG || !string.IsNullOrWhiteSpace(node.WireGuardConfig)) && !CoreManager.IsAdministrator())
            {
                RequestAdminElevationForTun();
                return;
            }

            await RunConnectionOperationAsync(node, false);
        }

        private async Task RunConnectionOperationAsync(VpnNode node, bool stop)
        {
            if (_connectionBusy) return;
            _connectionBusy = true;
            ShowBanner(stop ? "Остановка туннеля..." : "Запуск туннеля...");
            try {
                var settings = _state.Settings;
                bool ok = await Task.Run(() => {
                    if (stop) { _core.Stop(); return _core.LastError == null; }
                    return _core.Start(node, settings);
                });
                if (!ok) ShowBanner(_core.LastError ?? "Ошибка операции с туннелем");
            } catch (Exception ex) { ShowBanner(ex.Message); }
            finally { _connectionBusy = false; UpdateTrayState(); RenderCurrentTab(); }
        }

        private void RequestAdminElevationForTun()
        {
            try
            {
                StateStorage.Save(_state);
                var exe = Process.GetCurrentProcess().MainModule.FileName;
                _core.AppendLog("INFO", "TUN", "Запрос прав администратора для запуска Wintun TUN...");
                Process.Start(new ProcessStartInfo(exe)
                {
                    Verb = "runas",
                    Arguments = "--autoconnect --replace " + Process.GetCurrentProcess().Id,
                    UseShellExecute = true
                });
                _core.Stop();
                _forceExit = true;
                DisposeTray();
                Application.Current.Shutdown();
            }
            catch (System.ComponentModel.Win32Exception ex)
            {
                if (ex.NativeErrorCode == 1223)
                {
                    _core.AppendLog("WARN", "TUN", "Запрос прав администратора отменён пользователем");
                    ShowBanner("Для режима TUN требуются права администратора");
                }
                else
                {
                    _core.AppendLog("ERROR", "TUN", ex.Message);
                    ShowBanner("Не удалось запросить права администратора: " + ex.Message);
                }
            }
            catch (Exception ex)
            {
                _core.AppendLog("ERROR", "TUN", ex.Message);
                ShowBanner("Ошибка повышения прав: " + ex.Message);
            }
        }

        private async void SelectNode(string id)
        {
            if (_connectionBusy) return;
            _state.SelectedNodeId = id;
            StateStorage.Save(_state);
            if (_core.IsRunning)
            {
                var node = GetSelectedNode();
                if (node != null) await RunConnectionOperationAsync(node, false);
            }
            RenderCurrentTab();
        }

        private VpnNode GetSelectedNode()
        {
            return _state.Nodes.FirstOrDefault(n => n.Id == _state.SelectedNodeId) ?? _state.Nodes.FirstOrDefault();
        }

        private async Task PingNodeAsync(VpnNode node)
        {
            var ms = await CoreManager.MeasureTcpLatencyAsync(node.Host, node.Port);
            node.LastLatencyMs = ms;
            StateStorage.Save(_state);
            _core.AppendLog(ms.HasValue ? "INFO" : "WARN", "PING", string.Format("{0}:{1} -> {2}", node.Host, node.Port, ms.HasValue ? ms + " мс" : "нет ответа"));
            RenderCurrentTab();
        }

        private async Task RefreshStaleSubscriptionsAsync()
        {
            long now = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
            long maxAge = _state.Settings.SubscriptionIntervalHours * 3600000L;
            foreach (var sub in _state.Subscriptions.ToList())
                if (now - sub.LastUpdatedEpochMs > maxAge) await RefreshSubscriptionAsync(sub);
        }

        private async Task RefreshSubscriptionAsync(VpnSubscription sub)
        {
            ShowBanner("Обновление: " + sub.Name + "...");
            var res = await SubscriptionFetcher.FetchAsync(sub.Url);
            if (!string.IsNullOrEmpty(res.Error)) { sub.LastError = res.Error; StateStorage.Save(_state); ShowBanner(res.Error); return; }
            if ((string.IsNullOrWhiteSpace(sub.Name) || sub.Name == "Подписка") && !string.IsNullOrWhiteSpace(res.SuggestedName)) sub.Name = res.SuggestedName;
            sub.LastUpdatedEpochMs = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
            sub.UploadBytes = res.UploadBytes ?? sub.UploadBytes;
            sub.DownloadBytes = res.DownloadBytes ?? sub.DownloadBytes;
            sub.TotalBytes = res.TotalBytes ?? sub.TotalBytes;
            sub.NodeCount = res.Nodes.Count;
            sub.LastError = null;
            _state.Nodes.RemoveAll(n => n.SubscriptionId == sub.Id);
            foreach (var n in res.Nodes) { n.SubscriptionId = sub.Id; n.SubscriptionName = sub.Name; }
            _state.Nodes.InsertRange(0, res.Nodes);
            if (GetSelectedNode() == null && _state.Nodes.Count > 0) _state.SelectedNodeId = _state.Nodes[0].Id;
            StateStorage.Save(_state);
            ShowBanner(string.Format("Обновлено «{0}»: узлов {1}", sub.Name, res.Nodes.Count));
            RenderCurrentTab();
        }

        private void OpenImportDialog()
        {
            var win = new Window { Title = "Импорт профилей", Width = 420, Height = 420, WindowStartupLocation = WindowStartupLocation.CenterOwner, Owner = this, Background = Brush(_pal.Bg) };
            var sp = new StackPanel { Margin = new Thickness(20) };
            sp.Children.Add(new TextBlock { Text = "Вставьте ссылки (vless://, vmess://, trojan://, ss://, hy2://, tuic://, wg://, WireGuard INI, Base64 или URL подписки):", TextWrapping = TextWrapping.Wrap, Foreground = Brush(_pal.InkMuted), Margin = new Thickness(0, 0, 0, 10) });
            var tb = new TextBox { AcceptsReturn = true, Height = 175, Text = System.Windows.Clipboard.ContainsText() ? System.Windows.Clipboard.GetText() : "", VerticalScrollBarVisibility = ScrollBarVisibility.Auto };
            sp.Children.Add(tb);
            sp.Children.Add(ActionBtn("Открыть файл .conf / .vpn / .json", false, () => {
                var picker = new Microsoft.Win32.OpenFileDialog { Filter = "VPN profiles|*.conf;*.vpn;*.json;*.txt|All files|*.*" };
                if (picker.ShowDialog(win) == true) {
                    try {
                        if (new System.IO.FileInfo(picker.FileName).Length > 2 * 1024 * 1024) throw new InvalidOperationException("Файл слишком большой (максимум 2 МБ)");
                        var bytes = System.IO.File.ReadAllBytes(picker.FileName);
                        tb.Text = bytes.Length > 6 && (bytes[4] & 15) == 8 && bytes[0] == 0
                            ? "vpn://" + Convert.ToBase64String(bytes).Replace('+', '-').Replace('/', '_').TrimEnd('=')
                            : System.Text.Encoding.UTF8.GetString(bytes).TrimStart('\uFEFF');
                    } catch (Exception ex) { ShowBanner(ex.Message); }
                }
            }));
            var btn = ActionBtn("Импорт", true, async () =>
            {
                var txt = tb.Text.Trim();
                win.Close();
                if ((txt.StartsWith("https://", StringComparison.OrdinalIgnoreCase) || txt.StartsWith("http://", StringComparison.OrdinalIgnoreCase)) && !txt.Contains("\n"))
                    await AddSubscriptionAsync("", txt);
                else
                {
                    var parsed = UriConfigParser.ParseBatch(txt);
                    if (parsed.Count == 0) { ShowBanner("Поддерживаемые ключи не найдены"); return; }
                    _state.Nodes.InsertRange(0, parsed);
                    if (string.IsNullOrEmpty(_state.SelectedNodeId)) _state.SelectedNodeId = parsed[0].Id;
                    StateStorage.Save(_state);
                    ShowBanner("Импортировано узлов: " + parsed.Count);
                    RenderCurrentTab();
                }
            });
            btn.Margin = new Thickness(0, 12, 0, 0);
            sp.Children.Add(btn);
            win.Content = sp;
            win.ShowDialog();
        }

        private async Task AddSubscriptionAsync(string name, string url)
        {
            ShowBanner("Загрузка подписки...");
            var res = await SubscriptionFetcher.FetchAsync(url);
            if (!string.IsNullOrEmpty(res.Error)) { ShowBanner(res.Error); return; }
            var sub = new VpnSubscription
            {
                Name = string.IsNullOrWhiteSpace(name) ? (res.SuggestedName ?? "Подписка") : name.Trim(),
                Url = url.Trim(),
                LastUpdatedEpochMs = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(),
                NodeCount = res.Nodes.Count,
                UploadBytes = res.UploadBytes,
                DownloadBytes = res.DownloadBytes,
                TotalBytes = res.TotalBytes,
                ExpireEpochSec = res.ExpireEpochSec
            };
            _state.Subscriptions.Insert(0, sub);
            foreach (var n in res.Nodes) { n.SubscriptionId = sub.Id; n.SubscriptionName = sub.Name; }
            _state.Nodes.InsertRange(0, res.Nodes);
            if (GetSelectedNode() == null && res.Nodes.Count > 0) _state.SelectedNodeId = res.Nodes[0].Id;
            StateStorage.Save(_state);
            ShowBanner(string.Format("Подписка «{0}»: узлов {1}", sub.Name, res.Nodes.Count));
            RenderCurrentTab();
        }

        private static void AddMenuItem(ContextMenu menu, string title, Action action)
        {
            var item = new MenuItem { Header = title };
            item.Click += (s, e) => action();
            menu.Items.Add(item);
        }

        private void AttachManagementMenu(UIElement element, Func<ContextMenu> createMenu)
        {
            var timer = new System.Windows.Threading.DispatcherTimer { Interval = TimeSpan.FromMilliseconds(550) };
            bool opened = false;
            Action open = () => {
                var menu = createMenu();
                menu.PlacementTarget = element;
                menu.IsOpen = true;
            };
            timer.Tick += (s, e) => { timer.Stop(); opened = true; open(); };
            element.PreviewMouseLeftButtonDown += (s, e) => { opened = false; timer.Start(); };
            element.PreviewMouseLeftButtonUp += (s, e) => { timer.Stop(); if (opened) { e.Handled = true; opened = false; } };
            element.MouseLeave += (s, e) => timer.Stop();
            element.MouseRightButtonUp += (s, e) => { e.Handled = true; open(); };
        }

        private ContextMenu SubscriptionMenu(VpnSubscription sub)
        {
            var menu = new ContextMenu();
            AddMenuItem(menu, "Обновить подписку", async () => await RefreshSubscriptionAsync(sub));
            AddMenuItem(menu, "Копировать URL", () => System.Windows.Clipboard.SetText(sub.Url));
            AddMenuItem(menu, "Переименовать", () => {
                var win = new Window { Title = "Название подписки", Width = 360, Height = 150, Owner = this, WindowStartupLocation = WindowStartupLocation.CenterOwner };
                var panel = new StackPanel { Margin = new Thickness(12) };
                var box = new TextBox { Text = sub.Name, Margin = new Thickness(0, 0, 0, 8) };
                panel.Children.Add(box);
                panel.Children.Add(ActionBtn("Сохранить", true, () => {
                    if (string.IsNullOrWhiteSpace(box.Text)) return;
                    sub.Name = box.Text.Trim();
                    foreach (var node in _state.Nodes.Where(n => n.SubscriptionId == sub.Id)) node.SubscriptionName = sub.Name;
                    StateStorage.Save(_state); win.Close(); RenderCurrentTab();
                }));
                win.Content = panel; win.ShowDialog();
            });
            AddMenuItem(menu, "Удалить подписку", () => {
                if (MessageBox.Show(this, "Удалить подписку и её узлы?", "Подписка", MessageBoxButton.YesNo) != MessageBoxResult.Yes) return;
                _state.Subscriptions.RemoveAll(x => x.Id == sub.Id);
                _state.Nodes.RemoveAll(n => n.SubscriptionId == sub.Id);
                if (!_state.Nodes.Any(n => n.Id == _state.SelectedNodeId)) _state.SelectedNodeId = _state.Nodes.Select(n => n.Id).FirstOrDefault() ?? "";
                StateStorage.Save(_state); RenderCurrentTab();
            });
            return menu;
        }

        private void OpenSubscriptionsDialog()
        {
            var win = new Window { Title = "Подписки", Width = 420, Height = 460, WindowStartupLocation = WindowStartupLocation.CenterOwner, Owner = this, Background = Brush(_pal.Bg) };
            var sp = new StackPanel { Margin = new Thickness(20) };
            var nameBox = new TextBox { Margin = new Thickness(0, 2, 0, 8), Padding = new Thickness(8, 6, 8, 6) };
            string clip = System.Windows.Clipboard.ContainsText() ? System.Windows.Clipboard.GetText().Trim() : "";
            var urlBox = new TextBox { Text = (clip.StartsWith("https://", StringComparison.OrdinalIgnoreCase) || clip.StartsWith("http://", StringComparison.OrdinalIgnoreCase)) ? clip : "", Margin = new Thickness(0, 2, 0, 10), Padding = new Thickness(8, 6, 8, 6) };

            sp.Children.Add(new TextBlock { Text = "Название (подхватится само, если пусто)", Foreground = Brush(_pal.InkMuted), FontSize = 12 });
            sp.Children.Add(nameBox);
            sp.Children.Add(new TextBlock { Text = "URL подписки (https://...)", Foreground = Brush(_pal.InkMuted), FontSize = 12 });
            sp.Children.Add(urlBox);
            sp.Children.Add(ActionBtn("Добавить и загрузить", true, async () =>
            {
                if (string.IsNullOrWhiteSpace(urlBox.Text)) return;
                win.Close();
                await AddSubscriptionAsync(nameBox.Text, urlBox.Text);
            }));

            win.Content = new ScrollViewer { Content = sp };
            win.ShowDialog();
        }

        private void OpenAddRuleDialog(RuleAction action, RoutingRule existing = null)
        {
            var win = new Window { Title = "Правило маршрута", Width = 460, Height = 410, WindowStartupLocation = WindowStartupLocation.CenterOwner, Owner = this, Background = Brush(_pal.Bg) };
            var sp = new StackPanel { Margin = new Thickness(20) };
            var typeBox = new ComboBox { ItemsSource = Enum.GetValues(typeof(RuleMatchType)), SelectedItem = existing == null ? RuleMatchType.DomainSuffix : existing.MatchType, Margin = new Thickness(0, 2, 0, 8) };
            var actBox = new ComboBox { ItemsSource = Enum.GetValues(typeof(RuleAction)), SelectedItem = action, Margin = new Thickness(0, 2, 0, 8) };
            var patBox = new TextBox { Text = existing == null ? "" : existing.Pattern, Margin = new Thickness(0, 2, 0, 8), Padding = new Thickness(6) };
            sp.Children.Add(new TextBlock { Text = "Тип совпадения", Foreground = Brush(_pal.InkMuted) }); sp.Children.Add(typeBox);
            sp.Children.Add(new TextBlock { Text = "Действие", Foreground = Brush(_pal.InkMuted) }); sp.Children.Add(actBox);
            sp.Children.Add(new TextBlock { Text = "Шаблон или domain:, full:, geoip:, geosite:, list:", Foreground = Brush(_pal.InkMuted), TextWrapping = TextWrapping.Wrap }); sp.Children.Add(patBox);
            sp.Children.Add(ActionBtn("Выбрать TXT", false, () => {
                var dlg = new Microsoft.Win32.OpenFileDialog { Filter = "Текстовые списки|*.txt;*.list|Все файлы|*.*" };
                if (dlg.ShowDialog(win) == true) { typeBox.SelectedItem = RuleMatchType.List; patBox.Text = dlg.FileName; }
            }));
            sp.Children.Add(ActionBtn("Сохранить", true, () => {
                try {
                    var parsed = RoutingLists.Parse(patBox.Text, (RuleMatchType)typeBox.SelectedItem, (RuleAction)actBox.SelectedItem);
                    if (existing == null) _state.Settings.CustomRules.Insert(0, parsed);
                    else { existing.MatchType = parsed.MatchType; existing.Pattern = parsed.Pattern; existing.Action = parsed.Action; }
                    StateStorage.Save(_state); win.Close(); RenderCurrentTab();
                } catch (Exception ex) { System.Windows.MessageBox.Show(win, ex.Message); }
            }));
            win.Content = sp; win.ShowDialog();
        }

        private void OpenNodeOptionsMenu(VpnNode node)
        {
            var win = new Window { Title = node.Name, Width = 360, Height = 340, WindowStartupLocation = WindowStartupLocation.CenterOwner, Owner = this, Background = Brush(_pal.Bg) };
            var sp = new StackPanel { Margin = new Thickness(20) };
            Action<string, Action> addBtn = (lbl, act) =>
            {
                var b = ActionBtn(lbl, false, () => { win.Close(); act(); });
                b.Margin = new Thickness(0, 0, 0, 8);
                sp.Children.Add(b);
            };
            addBtn(node.IsPinned ? "Открепить с главного экрана" : "Закрепить на главном экране", () => { node.IsPinned = !node.IsPinned; StateStorage.Save(_state); RenderCurrentTab(); });
            addBtn("Проверить задержку (TCP Ping)", async () => await PingNodeAsync(node));
            addBtn("Редактировать параметры", () => OpenNodeEditor(node));
            addBtn("Копировать профиль", () => System.Windows.Clipboard.SetText(UriConfigParser.ExportToUri(node)));
            addBtn("Просмотр JSON и URI ссылки", () =>
            {
                var cfg = SingBoxConfigBuilder.BuildJson(node, _state.Settings);
                var uri = UriConfigParser.ExportToUri(node);
                var iw = new Window { Title = "Конфиг · " + node.Protocol, Width = 540, Height = 480, WindowStartupLocation = WindowStartupLocation.CenterOwner, Owner = this, Background = Brush(_pal.Bg) };
                iw.Content = new TextBox { Text = uri + "\r\n\r\n" + cfg, IsReadOnly = true, AcceptsReturn = true, FontFamily = new FontFamily("Consolas"), VerticalScrollBarVisibility = ScrollBarVisibility.Auto, Margin = new Thickness(12) };
                iw.ShowDialog();
            });
            addBtn("Удалить профиль", () =>
            {
                _state.Nodes.RemoveAll(x => x.Id == node.Id);
                if (_state.SelectedNodeId == node.Id) { var first = _state.Nodes.FirstOrDefault(); _state.SelectedNodeId = first != null ? first.Id : ""; }
                StateStorage.Save(_state);
                RenderCurrentTab();
            });
            win.Content = sp;
            win.ShowDialog();
        }

        private void OpenNodeEditor(VpnNode draft)
        {
            if (!string.IsNullOrWhiteSpace(draft.WireGuardConfig)) {
                var editor = new Window { Title = "Профиль Amnezia / WireGuard", Width = 540, Height = 500, Owner = this, WindowStartupLocation = WindowStartupLocation.CenterOwner };
                var panel = new StackPanel { Margin = new Thickness(16) };
                var title = new TextBox { Text = draft.Name, Margin = new Thickness(0, 0, 0, 8) };
                var text = new TextBox { Text = draft.WireGuardConfig, AcceptsReturn = true, Height = 320, VerticalScrollBarVisibility = ScrollBarVisibility.Auto };
                panel.Children.Add(title); panel.Children.Add(text);
                panel.Children.Add(ActionBtn("Сохранить", true, () => {
                    var parsed = AmneziaConfigParser.Parse(text.Text).SingleOrDefault();
                    if (parsed == null) { ShowBanner("Некорректный конфиг AmneziaWG / WireGuard"); return; }
                    parsed.Id = draft.Id; parsed.Name = string.IsNullOrWhiteSpace(title.Text) ? parsed.Name : title.Text;
                    parsed.SubscriptionId = draft.SubscriptionId; parsed.SubscriptionName = draft.SubscriptionName; parsed.IsPinned = draft.IsPinned;
                    _state.Nodes.RemoveAll(n => n.Id == draft.Id); _state.Nodes.Insert(0, parsed);
                    StateStorage.Save(_state); editor.Close(); RenderCurrentTab();
                }));
                editor.Content = panel; editor.ShowDialog(); return;
            }
            var win = new Window { Title = "Редактор профиля", Width = 420, Height = 520, WindowStartupLocation = WindowStartupLocation.CenterOwner, Owner = this, Background = Brush(_pal.Bg) };
            var sp = new StackPanel { Margin = new Thickness(20) };
            var protoBox = new ComboBox { ItemsSource = Enum.GetValues(typeof(ProtocolType)), SelectedItem = draft.Protocol, Margin = new Thickness(0, 2, 0, 8) };
            var nameBox = new TextBox { Text = draft.Name, Margin = new Thickness(0, 2, 0, 8), Padding = new Thickness(6) };
            var hostBox = new TextBox { Text = draft.Host, Margin = new Thickness(0, 2, 0, 8), Padding = new Thickness(6) };
            var portBox = new TextBox { Text = draft.Port.ToString(), Margin = new Thickness(0, 2, 0, 8), Padding = new Thickness(6) };
            var credBox = new TextBox { Text = draft.Credential, Margin = new Thickness(0, 2, 0, 8), Padding = new Thickness(6) };
            var sniBox = new TextBox { Text = draft.Sni, Margin = new Thickness(0, 2, 0, 12), Padding = new Thickness(6) };

            sp.Children.Add(new TextBlock { Text = "Протокол", Foreground = Brush(_pal.InkMuted) }); sp.Children.Add(protoBox);
            sp.Children.Add(new TextBlock { Text = "Название", Foreground = Brush(_pal.InkMuted) }); sp.Children.Add(nameBox);
            sp.Children.Add(new TextBlock { Text = "Сервер (Host / IP)", Foreground = Brush(_pal.InkMuted) }); sp.Children.Add(hostBox);
            sp.Children.Add(new TextBlock { Text = "Порт", Foreground = Brush(_pal.InkMuted) }); sp.Children.Add(portBox);
            sp.Children.Add(new TextBlock { Text = "UUID / Пароль / Ключ", Foreground = Brush(_pal.InkMuted) }); sp.Children.Add(credBox);
            sp.Children.Add(new TextBlock { Text = "SNI", Foreground = Brush(_pal.InkMuted) }); sp.Children.Add(sniBox);

            sp.Children.Add(ActionBtn("Сохранить", true, () =>
            {
                if (string.IsNullOrWhiteSpace(hostBox.Text)) return;
                draft.Protocol = (ProtocolType)protoBox.SelectedItem;
                draft.Name = string.IsNullOrWhiteSpace(nameBox.Text) ? hostBox.Text.Trim() : nameBox.Text.Trim();
                draft.Host = hostBox.Text.Trim();
                int p; draft.Port = int.TryParse(portBox.Text, out p) ? p : 443;
                draft.Credential = credBox.Text.Trim();
                draft.Sni = sniBox.Text.Trim();
                if (!_state.Nodes.Any(x => x.Id == draft.Id)) _state.Nodes.Insert(0, draft);
                _state.SelectedNodeId = draft.Id;
                StateStorage.Save(_state);
                win.Close();
                RenderCurrentTab();
            }));
            win.Content = new ScrollViewer { Content = sp };
            win.ShowDialog();
        }

        // ==================== MATERIAL YOU UI COMPONENTS ====================
        private Border Card(double radius, WpfColor bg)
        {
            return new Border { CornerRadius = new CornerRadius(radius), Background = Brush(bg), Padding = new Thickness(16) };
        }

        private Border Hairline()
        {
            return new Border { Height = 1, Background = Brush(_pal.Hairline), Margin = new Thickness(16, 0, 16, 0) };
        }

        private Border CategoryCard(Geometry icon, string title, string summary, Action onClick)
        {
            var card = Card(22, _pal.SurfaceLow);
            card.Margin = new Thickness(0, 0, 0, 10);
            card.Cursor = Cursors.Hand;
            card.MouseLeftButtonUp += (s, e) => onClick();
            var dock = new DockPanel();
            var ib = new Border { Width = 42, Height = 42, CornerRadius = new CornerRadius(14), VerticalAlignment = VerticalAlignment.Center, Background = _pal.SoftContainerBrush(), Child = IconPath(icon, _pal.OnSecondaryContainer, 20, false) };
            DockPanel.SetDock(ib, Dock.Left);
            var chev = IconPath(ClientyIconsWin.ChevronRight, _pal.InkMuted, 16, false);
            chev.VerticalAlignment = VerticalAlignment.Center;
            DockPanel.SetDock(chev, Dock.Right);
            var col = new StackPanel { Margin = new Thickness(14, 0, 10, 0), VerticalAlignment = VerticalAlignment.Center };
            col.Children.Add(new TextBlock { Text = title, FontSize = 16, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink) });
            col.Children.Add(new TextBlock { Text = summary, FontSize = 12, Foreground = Brush(_pal.InkMuted), TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 2, 0, 0) });
            dock.Children.Add(ib);
            dock.Children.Add(chev);
            dock.Children.Add(col);
            card.Child = dock;
            return card;
        }

        private UIElement SettingToggleRow(Geometry icon, string title, string subtitle, bool value, Action<bool> onChanged)
        {
            var dock = new DockPanel { Margin = new Thickness(0, 10, 0, 10) };
            var ib = new Border { Width = 36, Height = 36, CornerRadius = new CornerRadius(12), VerticalAlignment = VerticalAlignment.Center, Background = Brush(value ? _pal.PrimaryContainer : _pal.SurfaceHigh), Child = IconPath(icon, value ? _pal.OnPrimaryContainer : _pal.InkMuted, 18, false) };
            DockPanel.SetDock(ib, Dock.Left);
            var sw = MaterialSwitch(value, v => { onChanged(v); RenderCurrentTab(); });
            DockPanel.SetDock(sw, Dock.Right);
            var col = new StackPanel { Margin = new Thickness(12, 0, 12, 0), VerticalAlignment = VerticalAlignment.Center };
            col.Children.Add(new TextBlock { Text = title, FontSize = 14, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink), TextWrapping = TextWrapping.Wrap });
            col.Children.Add(new TextBlock { Text = subtitle, FontSize = 11, Foreground = Brush(_pal.InkMuted), TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 2, 0, 0) });
            dock.Children.Add(ib);
            dock.Children.Add(sw);
            dock.Children.Add(col);
            return dock;
        }

        private UIElement SettingValueRow(Geometry icon, string title, string subtitle, string currentVal, Action onClick)
        {
            var dock = new DockPanel { Margin = new Thickness(0, 10, 0, 10), Cursor = Cursors.Hand };
            dock.MouseLeftButtonUp += (s, e) => onClick();
            var ib = new Border { Width = 36, Height = 36, CornerRadius = new CornerRadius(12), Background = Brush(_pal.SurfaceHigh), VerticalAlignment = VerticalAlignment.Center, Child = IconPath(icon, _pal.InkMuted, 18, false) };
            DockPanel.SetDock(ib, Dock.Left);
            var chev = IconPath(ClientyIconsWin.ChevronRight, _pal.InkMuted, 16, false);
            chev.VerticalAlignment = VerticalAlignment.Center;
            DockPanel.SetDock(chev, Dock.Right);
            var col = new StackPanel { Margin = new Thickness(12, 0, 10, 0), VerticalAlignment = VerticalAlignment.Center };
            col.Children.Add(new TextBlock { Text = title, FontSize = 14, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink), TextWrapping = TextWrapping.Wrap });
            col.Children.Add(new TextBlock { Text = subtitle, FontSize = 11, Foreground = Brush(_pal.InkMuted), TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 2, 0, 6) });
            col.Children.Add(new Border
            {
                CornerRadius = new CornerRadius(10),
                Background = Brush(_pal.SecondaryContainer),
                Padding = new Thickness(10, 4, 10, 4),
                HorizontalAlignment = HorizontalAlignment.Left,
                Child = new TextBlock { Text = currentVal, FontSize = 12, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.OnSecondaryContainer) }
            });
            dock.Children.Add(ib);
            dock.Children.Add(chev);
            dock.Children.Add(col);
            return dock;
        }

        private UIElement MaterialRadioRow(string title, string subtitle, bool selected, Action onClick)
        {
            var row = new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 8, 0, 8), Cursor = Cursors.Hand };
            row.MouseLeftButtonUp += (s, e) => onClick();
            var outer = new Border
            {
                Width = 20, Height = 20, CornerRadius = new CornerRadius(10),
                BorderBrush = Brush(selected ? _pal.Accent : _pal.InkMuted),
                BorderThickness = new Thickness(2),
                VerticalAlignment = VerticalAlignment.Center,
                Child = selected ? new Ellipse { Width = 10, Height = 10, Fill = Brush(_pal.Accent) } : null
            };
            var col = new StackPanel { Margin = new Thickness(12, 0, 0, 0), VerticalAlignment = VerticalAlignment.Center };
            col.Children.Add(new TextBlock { Text = title, FontSize = 14, FontWeight = FontWeights.SemiBold, Foreground = Brush(_pal.Ink) });
            if (!string.IsNullOrEmpty(subtitle))
                col.Children.Add(new TextBlock { Text = subtitle, FontSize = 11, Foreground = Brush(_pal.InkMuted), TextWrapping = TextWrapping.Wrap });
            row.Children.Add(outer);
            row.Children.Add(col);
            return row;
        }

        private Border MaterialSwitch(bool checkedVal, Action<bool> onToggle)
        {
            var track = new Border
            {
                Width = 48, Height = 28, CornerRadius = new CornerRadius(14),
                Background = checkedVal ? _pal.PrimaryPillBrush() : Brush(_pal.SurfaceHigh),
                BorderBrush = Brush(checkedVal ? _pal.Accent : _pal.InkMuted),
                BorderThickness = new Thickness(checkedVal ? 0 : 1.5),
                Padding = new Thickness(3),
                Cursor = Cursors.Hand,
                VerticalAlignment = VerticalAlignment.Center
            };
            var thumb = new Ellipse
            {
                Width = checkedVal ? 20 : 16,
                Height = checkedVal ? 20 : 16,
                Fill = Brush(checkedVal ? _pal.OnAccent : _pal.InkMuted),
                HorizontalAlignment = checkedVal ? HorizontalAlignment.Right : HorizontalAlignment.Left,
                VerticalAlignment = VerticalAlignment.Center
            };
            track.Child = thumb;
            track.MouseLeftButtonUp += (s, e) => { e.Handled = true; onToggle(!checkedVal); };
            return track;
        }

        private Border TonalIconButton(Geometry icon, Action onClick)
        {
            var b = new Border
            {
                Width = 40, Height = 40, CornerRadius = new CornerRadius(14),
                Background = Brush(_pal.SecondaryContainer),
                Cursor = Cursors.Hand,
                Child = IconPath(icon, _pal.OnSecondaryContainer, 18, false)
            };
            b.MouseLeftButtonUp += (s, e) => { e.Handled = true; onClick(); };
            return b;
        }

        private Border FilledIconButton(Geometry icon, Action onClick)
        {
            var b = new Border
            {
                Width = 40, Height = 40, CornerRadius = new CornerRadius(14),
                Background = _pal.PrimaryPillBrush(),
                Cursor = Cursors.Hand,
                Child = IconPath(icon, _pal.OnAccent, 18, false)
            };
            b.MouseLeftButtonUp += (s, e) => { e.Handled = true; onClick(); };
            return b;
        }

        private Border FilterChipBtn(string label, bool selected, Action onClick)
        {
            var b = new Border
            {
                CornerRadius = new CornerRadius(12),
                Background = Brush(selected ? _pal.SecondaryContainer : _pal.Bg),
                BorderBrush = Brush(selected ? _pal.SecondaryContainer : _pal.Hairline),
                BorderThickness = new Thickness(1),
                Padding = new Thickness(12, 6, 12, 6),
                Margin = new Thickness(0, 0, 6, 6),
                Cursor = Cursors.Hand,
                Child = new TextBlock { Text = label, FontSize = 12, FontWeight = FontWeights.Medium, Foreground = Brush(selected ? _pal.OnSecondaryContainer : _pal.InkMuted) }
            };
            b.MouseLeftButtonUp += (s, e) => onClick();
            return b;
        }

        private Border ActionBtn(string text, bool primary, Action onClick, Geometry icon = null)
        {
            var row = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
            if (icon != null)
            {
                var ic = IconPath(icon, primary ? _pal.OnAccent : _pal.OnSecondaryContainer, 15, false);
                ic.Margin = new Thickness(0, 0, 6, 0);
                ic.VerticalAlignment = VerticalAlignment.Center;
                row.Children.Add(ic);
            }
            row.Children.Add(new TextBlock { Text = text, FontSize = 13, FontWeight = FontWeights.SemiBold, VerticalAlignment = VerticalAlignment.Center, Foreground = Brush(primary ? _pal.OnAccent : _pal.OnSecondaryContainer) });
            var b = new Border
            {
                CornerRadius = new CornerRadius(14),
                Background = primary ? _pal.PrimaryPillBrush() : Brush(_pal.SecondaryContainer),
                Padding = new Thickness(14, 9, 14, 9),
                Cursor = Cursors.Hand,
                Child = row
            };
            b.MouseLeftButtonUp += (s, e) => { e.Handled = true; onClick(); };
            return b;
        }

        private Viewbox IconPath(Geometry geom, WpfColor color, double size, bool filled)
        {
            var p = new WpfPath
            {
                Data = geom,
                StrokeThickness = 1.9,
                StrokeLineJoin = PenLineJoin.Round,
                StrokeStartLineCap = PenLineCap.Round,
                StrokeEndLineCap = PenLineCap.Round,
                SnapsToDevicePixels = false
            };
            if (filled) p.Fill = Brush(color); else p.Stroke = Brush(color);

            // Fixed 24x24 Canvas guarantees identical scale and dead-center alignment for every icon
            var canvas = new Canvas
            {
                Width = 24,
                Height = 24,
                Background = WpfBrushes.Transparent,
                ClipToBounds = true
            };
            canvas.Children.Add(p);

            return new Viewbox
            {
                Width = size,
                Height = size,
                Stretch = Stretch.Uniform,
                Child = canvas,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            };
        }

        private static WpfBrush Brush(WpfColor c) { return new SolidColorBrush(c); }

        private static string FormatSpeed(long bps)
        {
            double mbps = (bps * 8.0) / 1000000.0;
            if (mbps < 1.0) return string.Format("{0:0} Кбит/с", (bps * 8.0) / 1000.0);
            return string.Format("{0:0.0} Мбит/с", mbps);
        }

        private static string FormatBytes(long b)
        {
            if (b < 1024L * 1024L) return (b / 1024L) + " КБ";
            if (b < 1024L * 1024L * 1024L) return string.Format("{0:0.0} МБ", b / (1024.0 * 1024.0));
            return string.Format("{0:0.00} ГБ", b / (1024.0 * 1024.0 * 1024.0));
        }
    }
}

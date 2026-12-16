using System;
using System.Collections.Generic;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using Microsoft.Win32;

namespace ClientyYou.Windows
{
    public static class DeviceIdentity
    {
        private static readonly Lazy<string> Identity = new Lazy<string>(CreateIdentity);
        public static string Hwid { get { return Identity.Value; } }

        private static string CreateIdentity()
        {
            string seed = null;
            try {
                using (var root = RegistryKey.OpenBaseKey(RegistryHive.LocalMachine, RegistryView.Registry64))
                using (var key = root.OpenSubKey(@"SOFTWARE\Microsoft\Cryptography"))
                    if (key != null) seed = key.GetValue("MachineGuid") as string;
            } catch (System.Security.SecurityException) { }
              catch (UnauthorizedAccessException) { }
            if (string.IsNullOrWhiteSpace(seed))
            {
                // Kept outside state.json so restoring another device's backup cannot clone its ID.
                var dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "ClientyYouDevice");
                Directory.CreateDirectory(dir);
                var path = Path.Combine(dir, "device-id");
                if (!File.Exists(path))
                    using (var stream = new FileStream(path, FileMode.CreateNew, FileAccess.Write, FileShare.None))
                    using (var writer = new StreamWriter(stream)) writer.Write(Guid.NewGuid().ToString());
                seed = File.ReadAllText(path).Trim();
                if (seed.Length < 10) throw new InvalidDataException("Повреждён ID устройства");
            }
            using (var sha = SHA256.Create())
                return BitConverter.ToString(sha.ComputeHash(Encoding.UTF8.GetBytes("ClientyYou:Windows:" + seed)))
                    .Replace("-", "").ToLowerInvariant();
        }

        public static Dictionary<string, string> Headers()
        {
            return new Dictionary<string, string> {
                { "x-hwid", Hwid }, { "x-device-os", "Windows" },
                { "x-ver-os", Environment.OSVersion.Version.ToString() },
                { "x-device-model", Environment.Is64BitOperatingSystem ? "PC x64" : "PC x86" },
                { "User-Agent", "ClientyYou/1.2.9 (Windows; sing-box; AmneziaWG)" }
            };
        }
    }
}

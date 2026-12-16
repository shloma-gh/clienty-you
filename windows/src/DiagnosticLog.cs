using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text;
using System.Text.RegularExpressions;

namespace ClientyYou.Windows
{
    public static class DiagnosticLog
    {
        private static readonly object Gate = new object();
        private static readonly Regex Secrets = new Regex(@"(?i)(?:[a-z][a-z0-9+.-]*://[^\s]+|\b(?:privatekey|presharedkey|password|token|authorization|uuid|publickey)\s*[:=]\s*[^\s,;]+|\b[A-F0-9]{64}\b|\b[A-Za-z0-9+/]{43}=?|\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b)", RegexOptions.Compiled);
        public static string Clean(string value) { return Secrets.Replace(value ?? "", "[redacted]").Replace('\r', ' ').Replace('\n', ' '); }
        public static string DirectoryPath { get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "ClientyYou", "logs"); } }
        public static void Write(string level, string tag, string message)
        {
            try {
                lock (Gate) {
                    Directory.CreateDirectory(DirectoryPath);
                    var path = Path.Combine(DirectoryPath, "clienty.log");
                    if (File.Exists(path) && new FileInfo(path).Length > 1024 * 1024) {
                        var old = path + ".1";
                        if (File.Exists(old)) File.Delete(old);
                        File.Move(path, old);
                    }
                    File.AppendAllText(path, DateTimeOffset.Now.ToString("o") + " [" + Clean(level) + "/" + Clean(tag) + "] " + Clean(message) + Environment.NewLine, new UTF8Encoding(false));
                }
            } catch { /* Logging must never prevent connection or shutdown. */ }
        }
        public static string ReadRecent()
        {
            lock (Gate) {
                var result = new StringBuilder();
                foreach (var name in new[] { "clienty.log.1", "clienty.log" }) {
                    try {
                        var path = Path.Combine(DirectoryPath, name);
                        if (File.Exists(path)) result.Append(File.ReadAllText(path, Encoding.UTF8));
                    } catch { }
                }
                return result.ToString();
            }
        }
        public static void Clear()
        {
            lock (Gate) {
                foreach (var name in new[] { "clienty.log", "clienty.log.1" }) {
                    try { var path = Path.Combine(DirectoryPath, name); if (File.Exists(path)) File.Delete(path); } catch { }
                }
            }
        }
        public static List<string> ReadTunnelRing(string path, DateTime sinceUtc)
        {
            var entries = new List<KeyValuePair<long, string>>();
            using (var stream = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.ReadWrite | FileShare.Delete))
            using (var reader = new BinaryReader(stream)) {
                if (stream.Length < 8 + 2048 * 520 || reader.ReadUInt32() != 0x0badbabe) throw new InvalidDataException("Неизвестный формат журнала AmneziaWG");
                reader.ReadUInt32();
                var minNs = (sinceUtc.ToUniversalTime().Ticks - 621355968000000000L) * 100;
                for (int i = 0; i < 2048; i++) {
                    long ns = reader.ReadInt64();
                    var bytes = reader.ReadBytes(512);
                    if (ns < minNs) continue;
                    int end = Array.IndexOf(bytes, (byte)0);
                    string line = Encoding.UTF8.GetString(bytes, 0, end < 0 ? bytes.Length : end);
                    if (!line.StartsWith("[TUN] [ClientyYouAWG] ", StringComparison.Ordinal)) continue;
                    var stamp = new DateTime(621355968000000000L + ns / 100, DateTimeKind.Utc).ToLocalTime().ToString("yyyy-MM-dd HH:mm:ss.fff");
                    entries.Add(new KeyValuePair<long, string>(ns, stamp + " " + Clean(line)));
                }
            }
            return entries.OrderBy(e => e.Key).Select(e => e.Value).ToList();
        }
    }
}

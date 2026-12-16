using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Security.AccessControl;
using System.Security.Cryptography;
using System.Security.Principal;
using System.Text.RegularExpressions;
using System.Threading;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

namespace ClientyYou.Windows
{
    public sealed class AppUpdate
    {
        public Version Version;
        public string FilePath;
        public string Sha256;
    }

    public static class AppUpdater
    {
        public const string CurrentVersion = "1.2.9";
        private const string Api = "https://api.github.com/repos/shloma-gh/clienty-you/releases/latest";
        private const long MaxSize = 100L * 1024 * 1024;
        private static readonly Regex TagPattern = new Regex(@"\Av?(\d+\.\d+\.\d+)\z");

        private static string StageDirectory(string hash)
        {
            bool admin = CoreManager.IsAdministrator();
            string root = admin
                ? Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "ClientyYou", "Updates")
                : Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "ClientyYou", "Updates");
            if (admin) {
                var security = new DirectorySecurity();
                security.SetAccessRuleProtection(true, false);
                foreach (var sid in new[] { new SecurityIdentifier(WellKnownSidType.LocalSystemSid, null), new SecurityIdentifier(WellKnownSidType.BuiltinAdministratorsSid, null) })
                    security.AddAccessRule(new FileSystemAccessRule(sid, FileSystemRights.FullControl, InheritanceFlags.ContainerInherit | InheritanceFlags.ObjectInherit, PropagationFlags.None, AccessControlType.Allow));
                Directory.CreateDirectory(root, security);
                if ((File.GetAttributes(root) & FileAttributes.ReparsePoint) != 0 ||
                    (File.GetAttributes(Path.GetDirectoryName(root)) & FileAttributes.ReparsePoint) != 0)
                    throw new IOException("Каталог обновлений не должен быть ссылкой");
                Directory.SetAccessControl(root, security);
            } else Directory.CreateDirectory(root);
            string dir = Path.Combine(root, hash);
            Directory.CreateDirectory(dir);
            if ((File.GetAttributes(dir) & FileAttributes.ReparsePoint) != 0)
                throw new IOException("Каталог обновления не должен быть ссылкой");
            return dir;
        }

        public static AppUpdate ParseRelease(string json)
        {
            var release = new JavaScriptSerializer().Deserialize<Dictionary<string, object>>(json);
            var match = TagPattern.Match(Convert.ToString(release["tag_name"]));
            Version version;
            if (!match.Success || !Version.TryParse(match.Groups[1].Value, out version)) throw new InvalidDataException("Некорректная версия релиза");
            if (version <= new Version(CurrentVersion)) return null;
            var assets = release["assets"] as System.Collections.IEnumerable;
            if (assets == null) throw new InvalidDataException("В релизе отсутствуют файлы");
            foreach (var item in assets) {
                var asset = item as Dictionary<string, object>;
                if (asset == null || Convert.ToString(asset["name"]) != "ClientyYou.exe") continue;
                string url = Convert.ToString(asset["browser_download_url"]);
                string expectedUrl = "https://github.com/shloma-gh/clienty-you/releases/download/" + Convert.ToString(release["tag_name"]) + "/ClientyYou.exe";
                string digest = asset.ContainsKey("digest") ? Convert.ToString(asset["digest"]) : "";
                long size = Convert.ToInt64(asset["size"]);
                if (url != expectedUrl || !Regex.IsMatch(digest, @"\Asha256:[a-fA-F0-9]{64}\z") || size <= 0 || size > MaxSize)
                    throw new InvalidDataException("Релиз не содержит проверяемого Windows EXE");
                return new AppUpdate { Version = version, FilePath = url, Sha256 = digest.Substring(7).ToLowerInvariant() };
            }
            throw new InvalidDataException("В релизе нет ClientyYou.exe");
        }

        public static async Task<AppUpdate> CheckAndDownloadAsync()
        {
            ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12;
            using (var client = new HttpClient { Timeout = TimeSpan.FromMinutes(3) }) {
                client.DefaultRequestHeaders.UserAgent.ParseAdd("ClientyYou/" + CurrentVersion);
                client.DefaultRequestHeaders.Accept.ParseAdd("application/vnd.github+json");
                string json = await client.GetStringAsync(Api).ConfigureAwait(false);
                var update = ParseRelease(json);
                if (update == null) return null;
                string url = update.FilePath;
                var release = new JavaScriptSerializer().Deserialize<Dictionary<string, object>>(json);
                long size = 0;
                foreach (Dictionary<string, object> asset in (System.Collections.IEnumerable)release["assets"])
                    if (Convert.ToString(asset["name"]) == "ClientyYou.exe") size = Convert.ToInt64(asset["size"]);
                using (var timeout = new CancellationTokenSource(TimeSpan.FromMinutes(3))) {
                    string dir = StageDirectory(update.Sha256);
                    string path = Path.Combine(dir, "ClientyYou.exe");
                    if (File.Exists(path)) {
                        if ((File.GetAttributes(path) & FileAttributes.ReparsePoint) != 0)
                            throw new IOException("Файл обновления не должен быть ссылкой");
                        if (new FileInfo(path).Length == size && HashFile(path) == update.Sha256) {
                            update.FilePath = path;
                            return update;
                        }
                        File.Delete(path);
                    }
                    string partial = Path.Combine(dir, Guid.NewGuid().ToString("N") + ".download");
                    try {
                    // The GitHub API supplies the digest for this exact release asset.
                    using (var response = await client.GetAsync(url, HttpCompletionOption.ResponseHeadersRead, timeout.Token).ConfigureAwait(false)) {
                        response.EnsureSuccessStatusCode();
                        using (var input = await response.Content.ReadAsStreamAsync().ConfigureAwait(false))
                        using (var output = new FileStream(partial, FileMode.CreateNew, FileAccess.Write, FileShare.None)) {
                            var buffer = new byte[81920]; long total = 0; int count;
                            while ((count = await input.ReadAsync(buffer, 0, buffer.Length, timeout.Token).ConfigureAwait(false)) > 0) {
                                total += count;
                                if (total > size) throw new InvalidDataException("Размер обновления превышен");
                                await output.WriteAsync(buffer, 0, count, timeout.Token).ConfigureAwait(false);
                            }
                            if (total != size) throw new InvalidDataException("Загрузка обновления не завершена");
                        }
                    }
                    string hash = update.Sha256;
                    if (HashFile(partial) != hash) throw new InvalidDataException("SHA-256 обновления не совпадает");
                    File.Move(partial, path);
                    update.FilePath = path;
                    return update;
                    } finally { try { if (File.Exists(partial)) File.Delete(partial); } catch { } }
                }
            }
        }

        public static string HashFile(string path)
        {
            using (var input = File.OpenRead(path))
            using (var sha = SHA256.Create())
                return BitConverter.ToString(sha.ComputeHash(input)).Replace("-", "").ToLowerInvariant();
        }

        public static void StartInstaller(AppUpdate update, bool reconnect)
        {
            if (HashFile(update.FilePath) != update.Sha256) throw new InvalidDataException("SHA-256 обновления не совпадает");
            var current = Process.GetCurrentProcess();
            string target = current.MainModule.FileName;
            string probe = Path.Combine(Path.GetDirectoryName(target), Guid.NewGuid().ToString("N") + ".tmp");
            try {
                using (var test = new FileStream(probe, FileMode.CreateNew, FileAccess.Write, FileShare.None, 1, FileOptions.DeleteOnClose)) { }
            } catch (UnauthorizedAccessException) {
                throw new IOException("Нет прав на папку приложения. Запустите Clienty You от администратора.");
            }
            Process.Start(new ProcessStartInfo(update.FilePath) {
                UseShellExecute = false,
                CreateNoWindow = true,
                Arguments = "--apply-update " + current.Id + " \"" + target + "\" " + update.Sha256 + (reconnect ? " --autoconnect" : "")
            });
        }

        // Runs from the verified staged EXE after the original UI has stopped.
        public static void Apply(string[] args)
        {
            string target = args[2], hash = args[3], temp = null, backup = null;
            try {
                int pid = int.Parse(args[1]);
                try { using (var parent = Process.GetProcessById(pid)) {
                    if (!parent.WaitForExit(60000)) throw new TimeoutException("Приложение не завершилось");
                } } catch (ArgumentException) { }
                string source = Process.GetCurrentProcess().MainModule.FileName;
                if (!Regex.IsMatch(hash, @"\A[a-f0-9]{64}\z") || HashFile(source) != hash) throw new InvalidDataException("Проверка обновления не пройдена");
                temp = target + "." + Guid.NewGuid().ToString("N") + ".tmp";
                backup = target + "." + Guid.NewGuid().ToString("N") + ".previous";
                File.Copy(source, temp, false);
                if (HashFile(temp) != hash) throw new InvalidDataException("Проверка копии не пройдена");
                File.Replace(temp, target, backup);
                temp = null;
                using (var locked = new FileStream(target, FileMode.Open, FileAccess.Read, FileShare.Read)) {
                    if (HashFile(target) != hash) throw new InvalidDataException("Проверка установленного файла не пройдена");
                    Process.Start(new ProcessStartInfo(target) { UseShellExecute = false, Arguments = args.Length > 4 ? "--autoconnect" : "" });
                }
                try { File.Delete(backup); } catch { }
            } catch (Exception ex) {
                DiagnosticLog.Write("ERROR", "UPDATE", ex.Message);
                try {
                    if (backup != null && File.Exists(backup)) File.Replace(backup, target, null);
                    if (File.Exists(target)) Process.Start(new ProcessStartInfo(target) { UseShellExecute = false });
                } catch (Exception recovery) { DiagnosticLog.Write("ERROR", "UPDATE", recovery.Message); }
            } finally { if (temp != null) try { File.Delete(temp); } catch { } }
        }
    }
}

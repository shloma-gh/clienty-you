using System;
using System.IO;
using ClientyYou.Windows;

public static class UpdateHarness
{
    [STAThread]
    public static void Main(string[] args)
    {
        if (args.Length >= 4 && args[0] == "--apply-update") AppUpdater.Apply(args);
        else File.WriteAllText(Environment.GetEnvironmentVariable("CLIENTY_UPDATE_TEST_MARKER"), "started");
    }
}

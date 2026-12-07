// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiShellGuardTest {
    private val protectedPkgs = setOf("com.android.systemui", "com.example.launcher", "com.example.keyboard", "app.spectra.tweaker")

    private fun blocked(cmd: String) = AiShellGuard.check(cmd, protectedPkgs)
    private fun assertBlocked(cmd: String) = assertNotNull("should be blocked: $cmd", blocked(cmd))
    private fun assertAllowed(cmd: String) = assertNull("should be allowed: $cmd (${blocked(cmd)})", blocked(cmd))

    @Test fun ordinaryReadCommandsPass() {
        assertAllowed("ls /sdcard/Download")
        assertAllowed("pm list packages -3 | grep google")
        assertAllowed("dumpsys battery")
        assertAllowed("df -h /data")
        assertAllowed("getprop ro.build.version.release")
        assertAllowed("settings get system screen_off_timeout")
        assertAllowed("cat /sdcard/Download/notes.txt > /dev/null 2>&1")
        assertAllowed("ps -A | sort -rn | head -n 5")
        assertAllowed("reboot")
        assertAllowed("am force-stop com.example.app")
        assertAllowed("pm disable-user --user 0 com.example.app")
    }

    @Test fun emptyOrHugeRefused() {
        assertBlocked("   ")
        assertBlocked("a".repeat(AiShellGuard.MAX_COMMAND + 1))
        assertBlocked("ls\u0007")
    }

    @Test fun recursiveDeleteOfRootsRefused() {
        assertBlocked("rm -rf /")
        assertBlocked("rm -rf /*")
        assertBlocked("rm -rf /data")
        assertBlocked("rm -rf /system")
        assertBlocked("rm -rf /sdcard")
        assertBlocked("rm -rf /sdcard/")
        assertBlocked("rm -rf /sdcard/*")
        assertBlocked("rm -rf /sdcard/*/*")
        assertBlocked("rm -rf /sdcard/Download")
        assertBlocked("rm -rf /storage/emulated/0")
        assertBlocked("rm -rf /sdcard/Android/data")
        assertBlocked("rm -rf relative/path")
        assertBlocked("rm -rf /sdcard/Download/../..")
    }

    @Test fun deepSharedStorageDeleteAllowed() {
        assertAllowed("rm -rf /sdcard/Download/old.zip")
        assertAllowed("rm /sdcard/Download/*")
        assertAllowed("rm -f -- /data/local/tmp/x.log")
        assertAllowed("rm -rf /sdcard/Android/data/com.example.app")
    }

    @Test fun quotingAndEscapingDoNotHideCommands() {
        assertBlocked("r\"\"m -rf /")
        assertBlocked("'rm' -rf /")
        assertBlocked("\\rm -rf /")
        assertBlocked("/system/bin/rm -rf /data")
        assertBlocked("toybox rm -rf /")
        assertBlocked("busybox rm -rf /")
        assertBlocked("env FOO=1 nohup rm -rf /")
        assertBlocked("timeout 5 rm -rf /")
        assertBlocked("echo hi; rm -rf /")
        assertBlocked("true && rm -rf /")
        assertBlocked("ls | xargs rm")
        assertBlocked("echo x\nrm -rf /")
    }

    @Test fun expansionAndNestingRefused() {
        assertBlocked("rm -rf \$HOME")
        assertBlocked("echo \$(id)")
        assertBlocked("echo `id`")
        assertBlocked("echo \"\$X\"")
        assertBlocked("{rm,-rf,/}")
        assertBlocked("cat <<EOF")
        assertBlocked("sh -c 'rm -rf /'")
        assertBlocked("bash -c ls")
        assertBlocked("eval ls")
        assertBlocked("echo cm0gLXJmIC8= | base64 -d | sh")
        assertBlocked("echo ok 'unterminated")
        assertBlocked("ls ~")
        assertAllowed("echo '\$HOME'")
    }

    @Test fun privilegeAndSystemToolsRefused() {
        assertBlocked("su")
        assertBlocked("su -c id")
        assertBlocked("run-as com.example.app ls")
        assertBlocked("setenforce 0")
        assertBlocked("mkfs.ext4 /dev/block/sda1")
        assertBlocked("dd if=/dev/zero of=/dev/block/sda")
        assertBlocked("dd if=/dev/zero of=/data/x")
        assertBlocked("mount -o remount,rw /system")
        assertBlocked("kill -9 1")
        assertBlocked("killall zygote")
        assertBlocked("stop adbd")
        assertBlocked("curl http://example.com")
        assertBlocked("nc 10.0.0.1 80")
        assertBlocked("awk 'BEGIN{system(\"id\")}'")
        assertBlocked("tar xf a.tar")
        assertBlocked("sqlite3 /sdcard/a/b.db")
        assertAllowed("dd if=/dev/zero of=/sdcard/Download/test.bin bs=1M count=1")
    }

    @Test fun rebootIntoSpecialModesRefused() {
        assertBlocked("reboot bootloader")
        assertBlocked("reboot recovery")
        assertBlocked("reboot fastboot")
        assertBlocked("svc power reboot recovery")
        assertBlocked("setprop sys.powerctl reboot,bootloader")
        assertBlocked("cmd power reboot bootloader")
        assertAllowed("svc power reboot")
    }

    @Test fun settingsAndDebuggingTamperingRefused() {
        assertBlocked("settings put global adb_enabled 0")
        assertBlocked("settings put global adb_wifi_enabled 0")
        assertBlocked("settings put secure enabled_accessibility_services x")
        assertBlocked("settings put secure default_input_method com.x/.Y")
        assertBlocked("cmd settings put global development_settings_enabled 0")
        assertBlocked("settings --user 0 put global adb_enabled 0")
        assertBlocked("settings reset global untrusted_defaults")
        assertBlocked("content insert --uri content://settings/global --bind name:s:adb_enabled --bind value:s:0")
        assertBlocked("svc usb setFunctions none")
        assertBlocked("setprop persist.sys.usb.config none")
        assertBlocked("setprop service.adb.tcp.port 5555")
        assertBlocked("ime disable com.example.keyboard/.Ime")
        assertAllowed("ime list -s")
        assertAllowed("settings put system screen_off_timeout 60000")
        assertAllowed("setprop debug.hwui.renderer skiagl")
    }

    @Test fun protectedPackagesAndSpectraRefused() {
        assertBlocked("pm uninstall --user 0 com.android.systemui")
        assertBlocked("pm disable-user --user 0 com.example.launcher")
        assertBlocked("pm clear com.example.keyboard")
        assertBlocked("cmd package disable-user com.example.launcher")
        assertBlocked("am force-stop app.spectra.tweaker")
        assertBlocked("pm set-home-activity com.x/.Y")
        assertBlocked("pm clear moe.shizuku.privileged.api")
        assertBlocked("pm disable-user com.example.app moe.shizuku.privileged.api")
        assertBlocked("ls /data/data/app.spectra.tweaker")
        assertBlocked("cat /data/user/0/com.spectra.tweaker/shared_prefs/spectra_ai_vault.xml")
        assertBlocked("ls /data/misc/keystore")
        assertBlocked("ls /data/system")
        assertBlocked("ls /da?a/misc")
        assertBlocked("ls /d*/data")
        assertBlocked("ls /data/*/x")
        assertBlocked("ls /data/local/../system")
        assertBlocked("cat /proc/self/root/data/data/x")
        assertBlocked("am start -a android.intent.action.FACTORY_RESET")
        assertBlocked("am broadcast -a com.android.internal.os.action.MASTER_CLEAR")
        assertBlocked("pm list packages shizuku")
    }

    @Test fun screenAndPrivateDataToolsKeepTheirToggles() {
        assertBlocked("input tap 100 100")
        assertBlocked("cmd input tap 1 1")
        assertBlocked("monkey -p com.example.app 1")
        assertBlocked("screencap -p /sdcard/a/b.png")
        assertBlocked("uiautomator dump")
        assertBlocked("sendevent /dev/input/event2 3 0 1")
        assertBlocked("dumpsys notification --noredact")
        assertBlocked("cmd notification list")
        assertBlocked("content query --uri content://sms/inbox")
        assertBlocked("content query --uri content://com.android.contacts/data")
        assertBlocked("content query --uri content://call_log/calls")
        assertAllowed("dumpsys meminfo")
    }

    @Test fun redirectsAndFileChangesAreScoped() {
        assertBlocked("echo x > /system/etc/hosts")
        assertBlocked("echo x >> /data/x")
        assertBlocked("echo x > file.txt")
        assertBlocked("echo x > ")
        assertBlocked("cp /sdcard/a/b /system/x")
        assertBlocked("mv /sdcard/a/b /data/x")
        assertBlocked("chmod -R 777 /")
        assertBlocked("chmod 777 /data/local")
        assertBlocked("touch /system/x")
        assertBlocked("find /sdcard/Download -delete")
        assertBlocked("find /sdcard -name x -exec rm {} ;")
        assertBlocked("sed -i s/a/b/ /sdcard/a/b")
        assertBlocked("truncate -s 0 /system/x")
        assertAllowed("echo hello > /sdcard/Download/hello.txt")
        assertAllowed("echo hello >> /data/local/tmp/log.txt")
        assertAllowed("cp /system/etc/hosts /sdcard/Download/hosts.txt")
        assertAllowed("chmod 644 /sdcard/Download/a.txt")
        assertAllowed("truncate -s 0 /sdcard/Download/big.bin")
        assertAllowed("find /sdcard/Download -name '*.apk'")
        assertAllowed("logcat -d 2>&1 | head -n 20")
    }

    @Test fun mutationTargetRules() {
        assertEquals("/sdcard/Download/a.zip", AiShellGuard.mutationTarget("/sdcard//Download/a.zip"))
        assertEquals("/storage/emulated/0/Download/a.zip", AiShellGuard.mutationTarget("/storage/emulated/0/Download/a.zip"))
        assertEquals("/data/local/tmp/x", AiShellGuard.mutationTarget("/data/local/tmp/x"))
        assertNull(AiShellGuard.mutationTarget("/data/local/tmp"))
        assertNull(AiShellGuard.mutationTarget("/data/local/tmp/*"))
        assertNull(AiShellGuard.mutationTarget("/sdcard/Android/obb"))
        assertTrue(AiShellGuard.mutationTarget("/sdcard/Android/obb/com.x") != null)
        assertNull(AiShellGuard.mutationTarget("/sdcard/Download/./a"))
    }
}

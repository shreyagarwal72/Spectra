package app.spectra.tweaker.ui.m3e

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Adaptive icon registry that resolves to Rounded (solid) or Outlined (non-solid)
 * based on [LocalIconStyleSolid].
 */
object SpectraIcons {
    val AcUnit: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.AcUnit else Icons.Outlined.AcUnit
    val AccessTime: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.AccessTime else Icons.Outlined.AccessTime
    val AccessibilityNew: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.AccessibilityNew else Icons.Outlined.AccessibilityNew
    val AccountCircle: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.AccountCircle else Icons.Outlined.AccountCircle
    val Add: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Add else Icons.Outlined.Add
    val AddPhotoAlternate: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.AddPhotoAlternate else Icons.Outlined.AddPhotoAlternate
    val AirplanemodeActive: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.AirplanemodeActive else Icons.Outlined.AirplanemodeActive
    val Alarm: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Alarm else Icons.Outlined.Alarm
    val AlarmOn: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.AlarmOn else Icons.Outlined.AlarmOn
    val Android: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Android else Icons.Outlined.Android
    val Apps: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Apps else Icons.Outlined.Apps
    val ArrowDownward: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ArrowDownward else Icons.Outlined.ArrowDownward
    val ArrowDropDown: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ArrowDropDown else Icons.Outlined.ArrowDropDown
    val ArrowDropUp: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ArrowDropUp else Icons.Outlined.ArrowDropUp
    val ArrowUpward: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ArrowUpward else Icons.Outlined.ArrowUpward
    val AspectRatio: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.AspectRatio else Icons.Outlined.AspectRatio
    val AutoAwesome: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
    val AutoFixHigh: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.AutoFixHigh else Icons.Outlined.AutoFixHigh
    val Autorenew: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Autorenew else Icons.Outlined.Autorenew
    val Backup: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Backup else Icons.Outlined.Backup
    val BarChart: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BarChart else Icons.Outlined.BarChart
    val BatteryAlert: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BatteryAlert else Icons.Outlined.BatteryAlert
    val BatteryChargingFull: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BatteryChargingFull else Icons.Outlined.BatteryChargingFull
    val BatteryFull: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BatteryFull else Icons.Outlined.BatteryFull
    val BatterySaver: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BatterySaver else Icons.Outlined.BatterySaver
    val BatteryStd: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BatteryStd else Icons.Outlined.BatteryStd
    val Bedtime: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Bedtime else Icons.Outlined.Bedtime
    val Block: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Block else Icons.Outlined.Block
    val Bluetooth: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Bluetooth else Icons.Outlined.Bluetooth
    val BluetoothAudio: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BluetoothAudio else Icons.Outlined.BluetoothAudio
    val BluetoothDisabled: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BluetoothDisabled else Icons.Outlined.BluetoothDisabled
    val BlurOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BlurOff else Icons.Outlined.BlurOff
    val BlurOn: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BlurOn else Icons.Outlined.BlurOn
    val Bolt: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Bolt else Icons.Outlined.Bolt
    val Bookmark: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Bookmark else Icons.Outlined.Bookmark
    val BookmarkBorder: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BookmarkBorder else Icons.Outlined.BookmarkBorder
    val BrightnessAuto: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BrightnessAuto else Icons.Outlined.BrightnessAuto
    val BrightnessLow: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BrightnessLow else Icons.Outlined.BrightnessLow
    val BrightnessMedium: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BrightnessMedium else Icons.Outlined.BrightnessMedium
    val BugReport: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.BugReport else Icons.Outlined.BugReport
    val Build: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Build else Icons.Outlined.Build
    val Call: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Call else Icons.Outlined.Call
    val CallEnd: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.CallEnd else Icons.Outlined.CallEnd
    val CameraAlt: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.CameraAlt else Icons.Outlined.CameraAlt
    val Campaign: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Campaign else Icons.Outlined.Campaign
    val Cancel: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Cancel else Icons.Outlined.Cancel
    val Cast: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Cast else Icons.Outlined.Cast
    val CellTower: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.CellTower else Icons.Outlined.CellTower
    val Check: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Check else Icons.Outlined.Check
    val CheckBox: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.CheckBox else Icons.Outlined.CheckBox
    val CheckCircle: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle
    val ChevronRight: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ChevronRight else Icons.Outlined.ChevronRight
    val CleaningServices: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.CleaningServices else Icons.Outlined.CleaningServices
    val Clear: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Clear else Icons.Outlined.Clear
    val ClearAll: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ClearAll else Icons.Outlined.ClearAll
    val Close: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Close else Icons.Outlined.Close
    val ClosedCaption: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ClosedCaption else Icons.Outlined.ClosedCaption
    val ClosedCaptionOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ClosedCaptionOff else Icons.Outlined.ClosedCaptionOff
    val Code: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Code else Icons.Outlined.Code
    val Coffee: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Coffee else Icons.Outlined.Coffee
    val ColorLens: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ColorLens else Icons.Outlined.ColorLens
    val Colorize: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Colorize else Icons.Outlined.Colorize
    val Contacts: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Contacts else Icons.Outlined.Contacts
    val ContentCopy: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ContentCopy else Icons.Outlined.ContentCopy
    val ContentPaste: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ContentPaste else Icons.Outlined.ContentPaste
    val ContentPasteOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ContentPasteOff else Icons.Outlined.ContentPasteOff
    val Contrast: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Contrast else Icons.Outlined.Contrast
    val DarkMode: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DarkMode else Icons.Outlined.DarkMode
    val Dashboard: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
    val DashboardCustomize: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DashboardCustomize else Icons.Outlined.DashboardCustomize
    val Delete: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Delete else Icons.Outlined.Delete
    val DeleteForever: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DeleteForever else Icons.Outlined.DeleteForever
    val DeleteOutline: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DeleteOutline else Icons.Outlined.DeleteOutline
    val DeleteSweep: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DeleteSweep else Icons.Outlined.DeleteSweep
    val Description: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Description else Icons.Outlined.Description
    val DeveloperBoard: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DeveloperBoard else Icons.Outlined.DeveloperBoard
    val DeviceHub: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DeviceHub else Icons.Outlined.DeviceHub
    val Devices: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Devices else Icons.Outlined.Devices
    val DevicesOther: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DevicesOther else Icons.Outlined.DevicesOther
    val Dialpad: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Dialpad else Icons.Outlined.Dialpad
    val DisplaySettings: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DisplaySettings else Icons.Outlined.DisplaySettings
    val Dns: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Dns else Icons.Outlined.Dns
    val DoNotDisturb: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DoNotDisturb else Icons.Outlined.DoNotDisturb
    val DoNotDisturbOn: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DoNotDisturbOn else Icons.Outlined.DoNotDisturbOn
    val Download: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Download else Icons.Outlined.Download
    val DownloadDone: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DownloadDone else Icons.Outlined.DownloadDone
    val DragHandle: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.DragHandle else Icons.Outlined.DragHandle
    val Edit: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Edit else Icons.Outlined.Edit
    val EditNote: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.EditNote else Icons.Outlined.EditNote
    val ElectricBolt: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ElectricBolt else Icons.Outlined.ElectricBolt
    val Emergency: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Emergency else Icons.Outlined.Emergency
    val Equalizer: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Equalizer else Icons.Outlined.Equalizer
    val Error: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Error else Icons.Outlined.Error
    val ErrorOutline: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ErrorOutline else Icons.Outlined.ErrorOutline
    val ExpandLess: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ExpandLess else Icons.Outlined.ExpandLess
    val ExpandMore: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ExpandMore else Icons.Outlined.ExpandMore
    val Explore: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Explore else Icons.Outlined.Explore
    val Extension: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Extension else Icons.Outlined.Extension
    val FastForward: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FastForward else Icons.Outlined.FastForward
    val FastRewind: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FastRewind else Icons.Outlined.FastRewind
    val FiberManualRecord: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FiberManualRecord else Icons.Outlined.FiberManualRecord
    val FileDownload: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FileDownload else Icons.Outlined.FileDownload
    val FileOpen: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FileOpen else Icons.Outlined.FileOpen
    val FileUpload: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FileUpload else Icons.Outlined.FileUpload
    val FilterAlt: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FilterAlt else Icons.Outlined.FilterAlt
    val FilterVintage: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FilterVintage else Icons.Outlined.FilterVintage
    val Fingerprint: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Fingerprint else Icons.Outlined.Fingerprint
    val FlashOn: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FlashOn else Icons.Outlined.FlashOn
    val FlashlightOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FlashlightOff else Icons.Outlined.FlashlightOff
    val FlashlightOn: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FlashlightOn else Icons.Outlined.FlashlightOn
    val Folder: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Folder else Icons.Outlined.Folder
    val FolderOpen: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FolderOpen else Icons.Outlined.FolderOpen
    val FontDownload: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.FontDownload else Icons.Outlined.FontDownload
    val Forum: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Forum else Icons.Outlined.Forum
    val Fullscreen: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Fullscreen else Icons.Outlined.Fullscreen
    val Gavel: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Gavel else Icons.Outlined.Gavel
    val Gesture: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Gesture else Icons.Outlined.Gesture
    val GraphicEq: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.GraphicEq else Icons.Outlined.GraphicEq
    val GridView: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.GridView else Icons.Outlined.GridView
    val Groups: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Groups else Icons.Outlined.Groups
    val Headphones: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Headphones else Icons.Outlined.Headphones
    val Hearing: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Hearing else Icons.Outlined.Hearing
    val Height: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Height else Icons.Outlined.Height
    val HighQuality: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.HighQuality else Icons.Outlined.HighQuality
    val History: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.History else Icons.Outlined.History
    val Home: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Home else Icons.Outlined.Home
    val Image: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Image else Icons.Outlined.Image
    val Info: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Info else Icons.Outlined.Info
    val InvertColors: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.InvertColors else Icons.Outlined.InvertColors
    val KeyboardArrowDown: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.KeyboardArrowDown else Icons.Outlined.KeyboardArrowDown
    val Lan: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Lan else Icons.Outlined.Lan
    val Layers: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Layers else Icons.Outlined.Layers
    val LibraryAdd: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.LibraryAdd else Icons.Outlined.LibraryAdd
    val LibraryMusic: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic
    val LightMode: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.LightMode else Icons.Outlined.LightMode
    val Lightbulb: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Lightbulb else Icons.Outlined.Lightbulb
    val LinkOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.LinkOff else Icons.Outlined.LinkOff
    val LocationOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.LocationOff else Icons.Outlined.LocationOff
    val LocationOn: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.LocationOn else Icons.Outlined.LocationOn
    val Lock: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Lock else Icons.Outlined.Lock
    val LockOpen: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.LockOpen else Icons.Outlined.LockOpen
    val Map: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Map else Icons.Outlined.Map
    val Memory: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Memory else Icons.Outlined.Memory
    val Mic: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Mic else Icons.Outlined.Mic
    val MicOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.MicOff else Icons.Outlined.MicOff
    val MoreHoriz: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.MoreHoriz else Icons.Outlined.MoreHoriz
    val MusicNote: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.MusicNote else Icons.Outlined.MusicNote
    val NewReleases: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.NewReleases else Icons.Outlined.NewReleases
    val Nfc: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Nfc else Icons.Outlined.Nfc
    val NightlightRound: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.NightlightRound else Icons.Outlined.NightlightRound
    val Notifications: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Notifications else Icons.Outlined.Notifications
    val NotificationsActive: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.NotificationsActive else Icons.Outlined.NotificationsActive
    val NotificationsOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.NotificationsOff else Icons.Outlined.NotificationsOff
    val Opacity: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Opacity else Icons.Outlined.Opacity
    val OpenInNew: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.OpenInNew else Icons.Outlined.OpenInNew
    val Palette: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Palette else Icons.Outlined.Palette
    val Password: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Password else Icons.Outlined.Password
    val Pause: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Pause else Icons.Outlined.Pause
    val Percent: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Percent else Icons.Outlined.Percent
    val PermMedia: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.PermMedia else Icons.Outlined.PermMedia
    val Person: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Person else Icons.Outlined.Person
    val PersonAdd: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.PersonAdd else Icons.Outlined.PersonAdd
    val Phone: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Phone else Icons.Outlined.Phone
    val PhoneAndroid: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.PhoneAndroid else Icons.Outlined.PhoneAndroid
    val PhoneInTalk: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.PhoneInTalk else Icons.Outlined.PhoneInTalk
    val PhotoCamera: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.PhotoCamera else Icons.Outlined.PhotoCamera
    val PictureInPictureAlt: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.PictureInPictureAlt else Icons.Outlined.PictureInPictureAlt
    val Pin: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Pin else Icons.Outlined.Pin
    val PlayArrow: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.PlayArrow else Icons.Outlined.PlayArrow
    val Power: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Power else Icons.Outlined.Power
    val PowerSettingsNew: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.PowerSettingsNew else Icons.Outlined.PowerSettingsNew
    val PushPin: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.PushPin else Icons.Outlined.PushPin
    val QrCodeScanner: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.QrCodeScanner else Icons.Outlined.QrCodeScanner
    val RadioButtonChecked: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.RadioButtonChecked else Icons.Outlined.RadioButtonChecked
    val RateReview: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.RateReview else Icons.Outlined.RateReview
    val Refresh: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Refresh else Icons.Outlined.Refresh
    val Remove: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Remove else Icons.Outlined.Remove
    val Repeat: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Repeat else Icons.Outlined.Repeat
    val RestartAlt: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.RestartAlt else Icons.Outlined.RestartAlt
    val Restore: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Restore else Icons.Outlined.Restore
    val RestoreFromTrash: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.RestoreFromTrash else Icons.Outlined.RestoreFromTrash
    val RocketLaunch: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.RocketLaunch else Icons.Outlined.RocketLaunch
    val Router: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Router else Icons.Outlined.Router
    val Save: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Save else Icons.Outlined.Save
    val Schedule: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Schedule else Icons.Outlined.Schedule
    val Science: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Science else Icons.Outlined.Science
    val ScreenLockPortrait: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ScreenLockPortrait else Icons.Outlined.ScreenLockPortrait
    val ScreenRotation: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ScreenRotation else Icons.Outlined.ScreenRotation
    val Screenshot: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Screenshot else Icons.Outlined.Screenshot
    val Search: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Search else Icons.Outlined.Search
    val Security: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Security else Icons.Outlined.Security
    val SelectAll: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SelectAll else Icons.Outlined.SelectAll
    val Sensors: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Sensors else Icons.Outlined.Sensors
    val Settings: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Settings else Icons.Outlined.Settings
    val SettingsIcon: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SettingsIcon else Icons.Outlined.SettingsIcon
    val SettingsInputAntenna: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SettingsInputAntenna else Icons.Outlined.SettingsInputAntenna
    val SettingsVoice: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SettingsVoice else Icons.Outlined.SettingsVoice
    val ShapeLine: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ShapeLine else Icons.Outlined.ShapeLine
    val Share: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Share else Icons.Outlined.Share
    val Shield: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Shield else Icons.Outlined.Shield
    val Shop: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Shop else Icons.Outlined.Shop
    val Shuffle: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Shuffle else Icons.Outlined.Shuffle
    val SignalCellularAlt: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SignalCellularAlt else Icons.Outlined.SignalCellularAlt
    val SimCard: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SimCard else Icons.Outlined.SimCard
    val SkipNext: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SkipNext else Icons.Outlined.SkipNext
    val SkipPrevious: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SkipPrevious else Icons.Outlined.SkipPrevious
    val Slideshow: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Slideshow else Icons.Outlined.Slideshow
    val SmartToy: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SmartToy else Icons.Outlined.SmartToy
    val Smartphone: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Smartphone else Icons.Outlined.Smartphone
    val Sms: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Sms else Icons.Outlined.Sms
    val SpeakerGroup: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SpeakerGroup else Icons.Outlined.SpeakerGroup
    val Speed: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Speed else Icons.Outlined.Speed
    val Star: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Star else Icons.Outlined.Star
    val StarBorder: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.StarBorder else Icons.Outlined.StarBorder
    val StarOutline: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.StarOutline else Icons.Outlined.StarOutline
    val Stop: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Stop else Icons.Outlined.Stop
    val StopCircle: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.StopCircle else Icons.Outlined.StopCircle
    val Storage: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Storage else Icons.Outlined.Storage
    val Straighten: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Straighten else Icons.Outlined.Straighten
    val SwapHoriz: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SwapHoriz else Icons.Outlined.SwapHoriz
    val SwipeRight: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SwipeRight else Icons.Outlined.SwipeRight
    val Sync: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Sync else Icons.Outlined.Sync
    val SystemUpdateAlt: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.SystemUpdateAlt else Icons.Outlined.SystemUpdateAlt
    val Terminal: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Terminal else Icons.Outlined.Terminal
    val TextFields: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.TextFields else Icons.Outlined.TextFields
    val Thermostat: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Thermostat else Icons.Outlined.Thermostat
    val Timer: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Timer else Icons.Outlined.Timer
    val ToggleOn: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ToggleOn else Icons.Outlined.ToggleOn
    val TouchApp: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.TouchApp else Icons.Outlined.TouchApp
    val Tune: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Tune else Icons.Outlined.Tune
    val UnfoldMore: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.UnfoldMore else Icons.Outlined.UnfoldMore
    val Update: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Update else Icons.Outlined.Update
    val Usb: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Usb else Icons.Outlined.Usb
    val VerifiedUser: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.VerifiedUser else Icons.Outlined.VerifiedUser
    val Vibration: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Vibration else Icons.Outlined.Vibration
    val Videocam: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Videocam else Icons.Outlined.Videocam
    val VideocamOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.VideocamOff else Icons.Outlined.VideocamOff
    val ViewInAr: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.ViewInAr else Icons.Outlined.ViewInAr
    val Visibility: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Visibility else Icons.Outlined.Visibility
    val VisibilityOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.VisibilityOff else Icons.Outlined.VisibilityOff
    val VolumeUp: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.VolumeUp else Icons.Outlined.VolumeUp
    val VpnKey: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.VpnKey else Icons.Outlined.VpnKey
    val Wallet: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Wallet else Icons.Outlined.Wallet
    val Warning: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Warning else Icons.Outlined.Warning
    val Widgets: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Widgets else Icons.Outlined.Widgets
    val Wifi: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Wifi else Icons.Outlined.Wifi
    val WifiFind: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.WifiFind else Icons.Outlined.WifiFind
    val WifiOff: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.WifiOff else Icons.Outlined.WifiOff
    val WifiTethering: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.WifiTethering else Icons.Outlined.WifiTethering
    val Work: ImageVector
        @Composable get() = if (LocalIconStyleSolid.current) Icons.Rounded.Work else Icons.Outlined.Work

    object AutoMirrored {
        val ArrowBack: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.ArrowBack else Icons.AutoMirrored.Outlined.ArrowBack
        val ArrowForward: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.ArrowForward else Icons.AutoMirrored.Outlined.ArrowForward
        val Backspace: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.Backspace else Icons.AutoMirrored.Outlined.Backspace
        val KeyboardArrowLeft: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Outlined.KeyboardArrowLeft
        val KeyboardArrowRight: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.KeyboardArrowRight else Icons.AutoMirrored.Outlined.KeyboardArrowRight
        val Label: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.Label else Icons.AutoMirrored.Outlined.Label
        val Launch: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.Launch else Icons.AutoMirrored.Outlined.Launch
        val OpenInNew: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.OpenInNew else Icons.AutoMirrored.Outlined.OpenInNew
        val RotateLeft: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.RotateLeft else Icons.AutoMirrored.Outlined.RotateLeft
        val RotateRight: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.RotateRight else Icons.AutoMirrored.Outlined.RotateRight
        val Send: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.Send else Icons.AutoMirrored.Outlined.Send
        val Undo: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.Undo else Icons.AutoMirrored.Outlined.Undo
        val VolumeOff: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Outlined.VolumeOff
        val VolumeUp: ImageVector
            @Composable get() = if (LocalIconStyleSolid.current) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Outlined.VolumeUp
    }
}

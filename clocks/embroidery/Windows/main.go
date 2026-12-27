package main

import (
	_ "embed"
	wv "github.com/jchv/go-webview2"
	"github.com/jchv/go-webview2/webviewloader"
	"golang.org/x/sys/windows"
	"golang.org/x/sys/windows/registry"
	"os"
	"path/filepath"
	"runtime"
	"syscall"
	"time"
	"unsafe"
)

//go:embed index.html
var html string

//go:embed icon.png
var icon []byte

const title = "花刺繍の時計"

var user = windows.NewLazySystemDLL("user32.dll")
var notify = windows.NewLazySystemDLL("shell32.dll").NewProc("Shell_NotifyIconW")

func call(name string, args ...uintptr) uintptr {
	r, _, _ := user.NewProc(name).Call(args...)
	return r
}
func str(s string) uintptr { return uintptr(unsafe.Pointer(syscall.StringToUTF16Ptr(s))) }
func alert(s string)       { call("MessageBoxW", 0, str(s), str(title), 0x30) }
func find(parent, after uintptr, class string) uintptr {
	return call("FindWindowExW", parent, after, str(class), 0)
}

var host, above, win, owner, original, taskbar uintptr
var app wv.WebView

func desktop() bool {
	prog := find(0, 0, "Progman")
	if prog == 0 {
		return false
	}
	call("SendMessageTimeoutW", prog, 0x052c, 13, 0, 2, 800, 0)
	call("SendMessageTimeoutW", prog, 0x052c, 13, 1, 2, 800, 0)
	// Raised desktop in newer Windows 11 builds.
	def := find(prog, 0, "SHELLDLL_DefView")
	if def != 0 && (find(prog, 0, "WorkerW") != 0 || call("GetWindowLongW", prog, ^uintptr(19))&0x200000 != 0) {
		host = prog
		above = def
		return true
	}
	for h := call("GetTopWindow", 0); h != 0; h = call("GetWindow", h, 2) {
		if find(h, 0, "SHELLDLL_DefView") != 0 {
			host = find(0, h, "WorkerW")
			above = 0
			return host != 0
		}
	}
	return false
}
func fit() {
	var xy [2]int32
	call("ScreenToClient", host, uintptr(unsafe.Pointer(&xy)))
	call("SetWindowPos", win, above, uintptr(xy[0]), uintptr(xy[1]), call("GetSystemMetrics", 0), call("GetSystemMetrics", 1), 0x70)
}

const keyName = "EmbroideryHidetoOgawa"
const runKey = `Software\Microsoft\Windows\CurrentVersion\Run`

func enabled() bool {
	k, e := registry.OpenKey(registry.CURRENT_USER, runKey, registry.QUERY_VALUE)
	if e != nil {
		return false
	}
	defer k.Close()
	v, _, _ := k.GetStringValue(keyName)
	return v != ""
}
func toggle() error {
	k, _, e := registry.CreateKey(registry.CURRENT_USER, runKey, registry.SET_VALUE)
	if e != nil {
		return e
	}
	defer k.Close()
	if enabled() {
		return k.DeleteValue(keyName)
	}
	exe, e := os.Executable()
	if e != nil {
		return e
	}
	return k.SetStringValue(keyName, `"`+exe+`"`)
}

type trayData struct {
	Size                uint32
	Window              uintptr
	ID, Flags, Callback uint32
	Icon                uintptr
	Tip                 [128]uint16
	State, Mask         uint32
	Info                [256]uint16
	Timeout             uint32
	Caption             [64]uint16
	InfoFlags           uint32
	GUID                [16]byte
	Balloon             uintptr
}

var tray trayData

func trayCall(op uintptr) bool {
	r, _, _ := notify.Call(op, uintptr(unsafe.Pointer(&tray)))
	return r != 0
}
func menu() {
	m := call("CreatePopupMenu")
	defer call("DestroyMenu", m)
	flag := uintptr(0)
	if enabled() {
		flag = 8
	}
	call("AppendMenuW", m, flag, 1, str("Windows サインイン時に起動"))
	call("AppendMenuW", m, 0, 2, str("時計を再描画"))
	call("AppendMenuW", m, 0x800, 0, 0)
	call("AppendMenuW", m, 0, 3, str("終了"))
	var pt [2]int32
	call("GetCursorPos", uintptr(unsafe.Pointer(&pt)))
	call("SetForegroundWindow", owner)
	cmd := call("TrackPopupMenu", m, 0x102, uintptr(pt[0]), uintptr(pt[1]), 0, owner, 0)
	call("PostMessageW", owner, 0, 0, 0)
	switch cmd {
	case 1:
		if e := toggle(); e != nil {
			alert(e.Error())
		}
	case 2:
		app.SetHtml(html)
	case 3:
		app.Terminate()
	}
}
func proc(h, msg, w, l uintptr) uintptr {
	switch msg {
	case 0x8021:
		if l == 0x205 || l == 0x202 {
			menu()
		}
		return 0
	case 0x7e:
		if host != 0 {
			fit()
		}
		return 0
	case taskbar:
		trayCall(0)
		return 0
	}
	return call("CallWindowProcW", original, h, msg, w, l)
}
func main() {
	runtime.LockOSThread()
	mutex, e := windows.CreateMutex(nil, false, syscall.StringToUTF16Ptr(`Local\HidetoOgawaEmbroideryClock`))
	if e != nil {
		alert("時計はすでに起動しているか、起動できません。通知領域をご確認ください。")
		return
	}
	defer windows.CloseHandle(mutex)
	call("SetProcessDPIAware")
	if v, e := webviewloader.GetInstalledVersion(); e != nil || v == "" {
		alert("Microsoft Edge WebView2 ランタイムが見つかりません。Microsoft 公式サイトからインストールしてください。")
		return
	}
	for i := 0; i < 6 && !desktop(); i++ {
		time.Sleep(time.Second)
	}
	app = wv.NewWithOptions(wv.WebViewOptions{DataPath: filepath.Join(os.Getenv("LOCALAPPDATA"), "HidetoOgawa", "EmbroideryClock"), WindowOptions: wv.WindowOptions{Title: title, Width: 960, Height: 540, Center: true}})
	if app == nil {
		alert("時計の表示を開始できませんでした。")
		return
	}
	defer app.Destroy()
	win = uintptr(app.Window())
	owner = call("CreateWindowExW", 0x80, str("STATIC"), str(title), 0, 0, 0, 0, 0, 0, 0, 0, 0)
	taskbar = call("RegisterWindowMessageW", str("TaskbarCreated"))
	original = call("SetWindowLongPtrW", owner, ^uintptr(3), syscall.NewCallback(proc))
	tray = trayData{Size: uint32(unsafe.Sizeof(tray)), Window: owner, ID: 1, Flags: 7, Callback: 0x8021, Icon: call("CreateIconFromResourceEx", uintptr(unsafe.Pointer(&icon[0])), uintptr(len(icon)), 1, 0x30000, 32, 32, 0)}
	if tray.Icon == 0 {
		tray.Icon = call("LoadIconW", 0, 32512)
	}
	copy(tray.Tip[:], syscall.StringToUTF16(title+"  •  Hideto Ogawa"))
	if original == 0 || !trayCall(0) {
		alert("通知領域にアイコンを作成できませんでした。")
		return
	}
	defer trayCall(2)
	if host != 0 {
		style := call("GetWindowLongW", win, ^uintptr(15))
		call("SetWindowLongW", win, ^uintptr(15), 0x56000000)
		call("SetParent", win, host)
		if call("GetParent", win) == host {
			fit()
		} else {
			host = 0
			call("SetWindowLongW", win, ^uintptr(15), style)
		}
	}
	app.SetHtml(html)
	if host == 0 {
		alert("デスクトップに接続できないため、通常のウィンドウで表示します。")
	}
	app.Run()
}

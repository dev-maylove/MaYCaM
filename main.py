import os
from datetime import datetime

from kivy.app import App
from kivy.clock import Clock
from kivy.lang import Builder
from kivy.metrics import dp
from kivy.properties import StringProperty, BooleanProperty
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.popup import Popup
from kivy.uix.label import Label
from kivy.utils import platform

try:
    from plyer import camera, filechooser
except Exception:
    camera = None
    filechooser = None

KV = r"""
#:import dp kivy.metrics.dp

<MPButton@Button>:
    background_normal: ''
    background_down: ''
    background_color: (0.20, 0.17, 0.34, 1) if self.state == 'normal' else (0.32, 0.25, 0.52, 1)
    color: 1, 1, 1, 1
    bold: True
    font_size: '14sp'

<RootUI>:
    orientation: 'vertical'
    spacing: dp(8)
    padding: dp(14)
    canvas.before:
        Color:
            rgba: (0.025, 0.035, 0.06, 1)
        Rectangle:
            pos: self.pos
            size: self.size

    BoxLayout:
        size_hint_y: None
        height: dp(54)
        Label:
            text: '[b]MP CAM[/b]'
            markup: True
            font_size: '23sp'
            color: 0.95, 0.95, 1, 1
            halign: 'left'
            valign: 'middle'
            text_size: self.size
        Label:
            text: 'PYTHON EDITION'
            font_size: '10sp'
            color: 0.35, 0.85, 0.95, 1
            size_hint_x: None
            width: dp(112)

    BoxLayout:
        orientation: 'vertical'
        padding: dp(12)
        canvas.before:
            Color:
                rgba: (0.07, 0.085, 0.13, 1)
            RoundedRectangle:
                pos: self.pos
                size: self.size
                radius: [dp(18)]
        Label:
            text: '[b]CAMERA STUDIO[/b]'
            markup: True
            color: 0.85, 0.88, 1, 1
            font_size: '15sp'
            size_hint_y: None
            height: dp(36)
        Label:
            text: root.status
            color: 0.35, 0.88, 0.94, 1
            font_size: '13sp'
            halign: 'center'
            valign: 'middle'
            text_size: self.size
        Label:
            text: 'Python prototype: capture uses the Android camera app.\\nLive in-app preview and true manual Camera2 controls are planned for the next native bridge.'
            color: 0.68, 0.72, 0.82, 1
            font_size: '12sp'
            halign: 'center'
            valign: 'middle'
            text_size: self.width - dp(20), None

    BoxLayout:
        size_hint_y: None
        height: dp(42)
        spacing: dp(8)
        MPButton:
            text: 'PHOTO'
            on_release: root.take_photo()
        MPButton:
            text: 'VIDEO'
            on_release: root.record_video()

    BoxLayout:
        size_hint_y: None
        height: dp(92)
        spacing: dp(10)
        MPButton:
            text: 'GALLERY'
            on_release: root.open_gallery()
        MPButton:
            text: 'LAST FILE'
            on_release: root.show_last_file()
        MPButton:
            text: 'ABOUT'
            on_release: root.about()

    Widget:
        size_hint_y: 1

    Label:
        text: 'MP Cam • Android • Python / Kivy'
        size_hint_y: None
        height: dp(26)
        color: 0.42, 0.48, 0.60, 1
        font_size: '10sp'
"""

class RootUI(BoxLayout):
    status = StringProperty("READY • CAMERA ACCESS")
    last_file = StringProperty("")

    def _folder(self):
        app = App.get_running_app()
        path = os.path.join(app.user_data_dir, "MP_Cam")
        os.makedirs(path, exist_ok=True)
        return path

    def _filename(self, suffix):
        stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
        return os.path.join(self._folder(), f"MPCAM_{stamp}.{suffix}")

    def _notify(self, title, message):
        box = BoxLayout(orientation="vertical", padding=dp(12), spacing=dp(10))
        box.add_widget(Label(text=message, halign="center"))
        from kivy.uix.button import Button
        close = Button(text="OK", size_hint_y=None, height=dp(44))
        box.add_widget(close)
        popup = Popup(title=title, content=box, size_hint=(0.86, 0.42))
        close.bind(on_release=popup.dismiss)
        popup.open()

    def take_photo(self):
        if platform != "android":
            self._notify("Photo", "Photo capture is available on Android builds.")
            return
        if camera is None:
            self._notify("Camera unavailable", "Plyer camera provider is not available.")
            return
        path = self._filename("jpg")
        self.status = "OPENING PHOTO CAMERA..."
        try:
            camera.take_picture(filename=path, on_complete=self._photo_done)
        except Exception as exc:
            self.status = "PHOTO ERROR"
            self._notify("Camera error", str(exc))

    def _photo_done(self, path):
        if path and os.path.exists(path):
            self.last_file = path
            self.status = "PHOTO SAVED"
        else:
            self.status = "PHOTO CANCELLED"

    def record_video(self):
        if platform != "android":
            self._notify("Video", "Video recording is available on Android builds.")
            return
        if camera is None:
            self._notify("Camera unavailable", "Plyer camera provider is not available.")
            return
        path = self._filename("mp4")
        self.status = "OPENING VIDEO CAMERA..."
        try:
            camera.record_video(filename=path, on_complete=self._video_done)
        except Exception as exc:
            self.status = "VIDEO ERROR"
            self._notify("Video error", str(exc))

    def _video_done(self, path):
        if path and os.path.exists(path):
            self.last_file = path
            self.status = "VIDEO SAVED"
        else:
            self.status = "VIDEO CANCELLED"

    def open_gallery(self):
        if platform == "android":
            try:
                from jnius import autoclass
                Intent = autoclass("android.content.Intent")
                Uri = autoclass("android.net.Uri")
                PythonActivity = autoclass("org.kivy.android.PythonActivity")
                intent = Intent(Intent.ACTION_VIEW)
                intent.setType("image/*")
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                PythonActivity.mActivity.startActivity(intent)
                self.status = "GALLERY OPENED"
                return
            except Exception as exc:
                self._notify("Gallery", f"Unable to open gallery: {exc}")
        else:
            self._notify("Gallery", "Gallery integration is available in the Android APK.")

    def show_last_file(self):
        if self.last_file:
            self._notify("Last capture", self.last_file)
        else:
            self._notify("Last capture", "Belum ada foto atau video yang diambil.")

    def about(self):
        self._notify("MP Cam Python", "MP Cam Python Edition\\nBuilt with Python, Kivy and Plyer.\\nThis is a starter prototype.")

class MPCamApp(App):
    def build(self):
        self.title = "MP Cam"
        Builder.load_string(KV)
        return RootUI()

if __name__ == "__main__":
    MPCamApp().run()

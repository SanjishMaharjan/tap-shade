package app.tapshade;

/** What a tap can do. Names are stored in settings, so do not rename them. */
enum Action {
    SHADE("Notifications", "Pull down the notification shade", R.drawable.ic_shade),
    SCREENSHOT("Screenshot", "Capture the screen. Needs accessibility", R.drawable.ic_shot),
    CAMERA("Camera", "Tap to open the camera, tap again to take a photo", R.drawable.ic_camera),
    TIMER("Timer", "Start a countdown in your clock app", R.drawable.ic_timer),
    MENU("Ask me", "Show all actions and choose each time", R.drawable.ic_menu);

    final String title, detail;
    final int icon;
    Action(String title, String detail, int icon) {
        this.title = title;
        this.detail = detail;
        this.icon = icon;
    }
}

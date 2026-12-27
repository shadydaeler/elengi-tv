package com.gathin.tvhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Full-screen remote UI. Coordinates are in the reference 1280 by 720 stage. */
@android.annotation.SuppressLint("ViewConstructor") // Constructed directly with the live app adapter.
final class VerticalDial extends View {
    private static final int TOOLS_X = 200, TOOLS_Y = 36, TOOL_SIZE = 44, TOOL_STEP = 56;
    private static final int MAX_WIFI_WIDTH = 204, LABEL_X = 42, LABEL_END_PADDING = 16;
    private static final int MAX_LABEL_WIDTH = MAX_WIFI_WIDTH - LABEL_X - LABEL_END_PADDING;
    private int wifiWidth = TOOL_SIZE;
    private final TextPaint networkPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private String networkLabel = "", networkPreview = "";
    private float networkOverflow;
    private long scrollStart;
    private final Runnable redrawNetwork = this::invalidate;
    private final Runnable finishNetworkScroll = () -> {
        scrollStart = 0;
        invalidate();
    };

    private int toolX(int index) {
        return TOOLS_X + TOOL_STEP * index + (index == 0 ? 0 : wifiWidth - TOOL_SIZE);
    }

    private void layoutToolIcons() {
        for (int i = 0; i < toolIcons.length; i++) {
            int x = toolX(i);
            toolIcons[i].setBounds(x + 10, TOOLS_Y + 10, x + TOOL_SIZE - 10, TOOLS_Y + TOOL_SIZE - 10);
        }
    }
    private static final int DIAL = 0, GRID = 1, BAR = 2;
    private static final String[] TOOLS = {"Wi-Fi", "Inputs", "Settings"};
    private final AppAdapter apps;
    private final View[] buttons;
    private final Drawable[] toolIcons;
    private final SharedPreferences state;
    private final List<Integer> order = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Typeface regular, bold;
    private final RectF box = new RectF();
    private final Rect saved = new Rect();
    private final Path path = new Path();
    private final ValueAnimator motion = new ValueAnimator();
    private final ValueAnimator opening = ValueAnimator.ofFloat(0f, 1f);
    private final RectF launchBounds = new RectF();
    private BitmapShader launchArt;
    private final Matrix launchMatrix = new Matrix();
    private final Paint launchPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private boolean launchIcon;
    private Bitmap launchScene;
    private final Paint scenePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private String launchKey;
    private float launchProgress;
    private final Runnable resetOpening = this::cancelOpening;
    private final boolean animate;
    private final Runnable minute = this::tick;
    private final Paint clockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String clock = "", meridiem = "", weekday = "", date = "";
    private int index, zone, cursor, accent;
    private final List<Integer> visible = new ArrayList<>();
    private final java.util.Set<String> hidden = new java.util.HashSet<>();
    private static final int BROWSE = 0, OPTIONS = 1, MOVE = 2, SELECT = 3;
    private int edit, option;
    private boolean pressed;
    private final Runnable hold = this::beginEdit;
    private float offset, expansion;
    private String heroTitle = "", heroDetail = "", heroPackage = "", lastOpened = "";
    private long titleStart;
    private float outgoingAlpha;
    private static final int OUT_MS = 135, IN_MS = 235;
    private final ValueAnimator expand = new ValueAnimator();
    // Keyed by adapter position, invalidated whenever the catalog changes.
    private final android.util.LruCache<Integer, Bitmap> backgrounds = new android.util.LruCache<>(24);
    private final android.util.LruCache<Integer, Bitmap> tiles = new android.util.LruCache<Integer, Bitmap>(4096) {
        @Override protected int sizeOf(Integer key, Bitmap image) {
            return (image.getAllocationByteCount() + 1023) / 1024;
        }
    };
    private final Paint imagePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private float opacity = 1f;
    private int warmIndex;
    private final Runnable warm = new Runnable() {
        @Override public void run() {
            if (!isShown() || warmIndex >= Math.min(COLS * VISIBLE_ROWS, order.size())) return;
            if (!motion.isRunning() && !expand.isRunning() && launchArt == null && previous == null) {
                int pos = order.get(warmIndex++);
                if (apps.artworkAt(pos) != null) {
                    tileImage(pos, true);
                    if (order.size() <= 9) tileImage(pos, false);
                }
                backgroundFor(pos, apps.ambientColorAt(pos));
            }
            postDelayed(this, 60);
        }
    };

    void clearImages() {
        launchScene = null;
        removeCallbacks(warm);
        backgrounds.evictAll();
        tiles.evictAll();
        previous = backdrop = null;
    }

    private Bitmap backdrop;
    private Bitmap previous;
    // Blend at texture resolution. A single opaque draw then covers the TV.
    private static final int MESH_W = 96, MESH_H = 54;
    private static final float[] MESH = buildMesh();
    private final Bitmap blend = Bitmap.createBitmap(MESH_W, MESH_H, Bitmap.Config.ARGB_8888);
    private final Canvas mixer = new Canvas(blend);
    private String pendingSelection;
    private final Runnable saveSelection = this::persistSelection;

    private void persistSelection() {
        if (pendingSelection != null) {
            state.edit().putString("selected", pendingSelection).apply();
            pendingSelection = null;
        }
    }

    private void flushSelection() {
        removeCallbacks(saveSelection);
        saveSelection.run();
    }
    private int fromAccent;
    private long fadeStart;
    private static final int SETTLE_MS = 110, FADE_MS = 820;
    private final Paint backgroundPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF stage = new RectF(0, 0, 1280, 720);
    private static final int COLS = 4, VISIBLE_ROWS = 3, DIAL_X = 1020, DIAL_Y = 225;
    private static final int GRID_FOCUS_WIDTH = 284, DIAL_WIDTH = 390, DIAL_HEIGHT = 186;
    private int scrollDirection = 1;

    VerticalDial(Context context, AppAdapter apps, boolean animate, View... buttons) {
        super(context);
        this.apps = apps;
        this.buttons = buttons;
        toolIcons = new Drawable[] {
                context.getDrawable(R.drawable.ic_wifi).mutate(),
                context.getDrawable(R.drawable.ic_input).mutate(),
                context.getDrawable(R.drawable.ic_settings).mutate()
        };
        layoutToolIcons();
        this.animate = animate;
        opening.setDuration(420);
        opening.setInterpolator(new android.view.animation.PathInterpolator(.24f, .06f, .28f, 1f));
        opening.addUpdateListener(a -> {
            launchProgress = (float) a.getAnimatedValue();
            invalidate();
            // Let Android start the task while the last part of the zoom settles.
            if (launchKey != null && launchProgress >= .92f) {
                int pos = apps.positionOf(launchKey);
                launchKey = null;
                if (pos < 0 || !hasWindowFocus()) {
                    cancelOpening();
                    return;
                }
                postDelayed(resetOpening, 1200);
                apps.launchAt(pos, true);
            }
        });
        state = context.getSharedPreferences("vertical_dial", Context.MODE_PRIVATE);
        regular = getResources().getFont(R.font.montserrat_medium);
        networkPaint.setTypeface(regular);
        networkPaint.setTextSize(17);
        bold = Typeface.create(regular, Typeface.BOLD);
        clockPaint.setTypeface(getResources().getFont(R.font.saira_semicondensed_bold));
        clockPaint.setTextSize(98);
        clockPaint.setTextAlign(Paint.Align.CENTER);
        clockPaint.setColor(Color.WHITE);
        // The page travels a full screen, so it needs much less overshoot than a tile.
        expand.setInterpolator(t -> spring(t, 9.8));
        expand.addUpdateListener(a -> {
            expansion = (float) a.getAnimatedValue();
            invalidate();
        });
        motion.setInterpolator(t -> spring(t, 5.6));
        motion.addUpdateListener(a -> {
            offset = (float) a.getAnimatedValue();
            invalidate();
        });
    }

    void showInputsPopup(android.widget.PopupWindow popup) {
        popup.showAtLocation(this, android.view.Gravity.TOP | android.view.Gravity.START,
                toolX(1) * getWidth() / 1280, (TOOLS_Y + TOOL_SIZE + 12) * getHeight() / 720);
    }

    private void tick() {
        removeCallbacks(minute);
        long now = System.currentTimeMillis();
        Date today = new Date(now);
        boolean fullDay = DateFormat.is24HourFormat(getContext());
        java.util.Locale locale = java.util.Locale.getDefault();
        clock = DateFormat.format(fullDay ? "HH:mm" : "hh:mm", today).toString();
        meridiem = fullDay ? "" : DateFormat.format("a", today).toString();
        weekday = DateFormat.format("EEEE", today).toString().toUpperCase(locale);
        date = DateFormat.format(DateFormat.getBestDateTimePattern(locale, "MMMMd"), today).toString();
        invalidate();
        postDelayed(minute, 60000 - System.currentTimeMillis() % 60000);
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            tick();
            restartNetworkScroll();
        } else {
            cancelOpening();
            removeCallbacks(redrawNetwork);
            removeCallbacks(finishNetworkScroll);
            removeCallbacks(minute);
            removeCallbacks(warm);
            flushSelection();
        }
    }

    @Override protected void onDetachedFromWindow() {
        cancelOpening();
        removeCallbacks(redrawNetwork);
        removeCallbacks(finishNetworkScroll);
        removeCallbacks(minute);
        removeCallbacks(warm);
        motion.cancel();
        expand.cancel();
        cancelPress();
        super.onDetachedFromWindow();
    }

    void refresh() {
        cancelOpening();
        flushSelection();
        motion.cancel();
        offset = 0;
        expand.cancel();
        expansion = 0;
        cancelPress();
        edit = BROWSE;
        order.clear();
        hidden.clear();
        hidden.addAll(state.getStringSet("hidden", java.util.Collections.emptySet()));
        for (String key : state.getString("order", "").split(",")) {
            int pos = apps.positionOf(key);
            if (pos >= 0 && !apps.labelAt(pos).isEmpty() && !order.contains(pos)) order.add(pos);
        }
        int selected = apps.positionOf(state.getString("selected", null));
        for (int p = 0; p < apps.appCount(); p++) {
            if (apps.labelAt(p).isEmpty() || order.contains(p)) continue;
            order.add(p);
        }
        index = Math.max(0, order.indexOf(selected));
        zone = DIAL;
        rebuildVisible();
        update(true);
        removeCallbacks(warm);
        warmIndex = 0;
        postDelayed(warm, 400);
    }

    private void rebuildVisible() {
        visible.clear();
        for (int i = 0; i < order.size(); i++)
            if (!hidden.contains(apps.keyAt(order.get(i)))) visible.add(i);
        if (zone != GRID && !visible.isEmpty() && !visible.contains(index)) index = visible.get(0);
    }

    private int at(int delta) {
        if (delta == 0 || visible.isEmpty()) return order.get(index);
        int start = Math.max(0, visible.indexOf(index));
        return order.get(visible.get(Math.floorMod(start + delta, visible.size())));
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) {
            if (launchKey != null) cancelOpening();
            cancelPress();
            flushSelection();
        }
    }

    private void cancelPress() {
        pressed = false;
        removeCallbacks(hold);
    }

    private void beginEdit() {
        if (!pressed || edit != BROWSE) return;
        cancelPress();
        if (zone == DIAL) {
            edit = SELECT;
            zone = GRID;
            animateGrid();
        } else {
            edit = MOVE;
        }
        invalidate();
    }

    private void toggleHome() {
        String key = apps.keyAt(at(0));
        if (!hidden.add(key)) hidden.remove(key);
        saveHome();
    }

    private void saveHome() {
        state.edit().putStringSet("hidden", new java.util.HashSet<>(hidden)).apply();
        rebuildVisible();
        invalidate();
    }

    private void openOptions() {
        cancelPress();
        option = 0;
        edit = OPTIONS;
        invalidate();
    }

    private void saveOrder() {
        List<String> keys = new ArrayList<>();
        for (int pos : order) keys.add(apps.keyAt(pos));
        state.edit().putString("order", android.text.TextUtils.join(",", keys)).apply();
    }

    private void chooseOption() {
        if (option == 0) edit = MOVE;
        else if (option == 3) edit = BROWSE;
        else {
            if (option == 1) toggleHome();
            else {
                boolean clear = visible.size() == order.size();
                hidden.clear();
                if (clear) for (int pos : order) hidden.add(apps.keyAt(pos));
                saveHome();
            }
            edit = BROWSE;
        }
        invalidate();
    }

    private int neighbor(int key) {
        int col = index % COLS;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int step = key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
            return Math.floorMod(index + step, order.size());
        }
        int rows = 1 + (order.size() - 1 - col) / COLS;
        int step = key == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1;
        return col + COLS * Math.floorMod(index / COLS + step, rows);
    }

    void returnHome() {
        cancelOpening();
        cancelPress();
        if (edit == MOVE) saveOrder();
        edit = BROWSE;
        zone = DIAL;
        rebuildVisible();
        expand.cancel();
        expansion = 0;
        update(true);
    }

    // Warp four overlapping pools of light once. Every app uses the same contours,
    // so changing selection only crossfades the tint and never moves the highlights.
    private static float[] buildMesh() {
        float[] mesh = new float[MESH_W * MESH_H];
        for (int y = 0; y < MESH_H; y++) {
            double v = (y + .5) / MESH_H;
            for (int x = 0; x < MESH_W; x++) {
                double u = (x + .5) / MESH_W;
                double a = u + .09 * Math.sin(5 * v + 2 * u);
                double b = v + .13 * Math.sin(7 * u - 2 * v);
                mesh[y * MESH_W + x] = (float) (.15
                        + .25 * glow((a - .04) / .29, (b - .08) / .32)
                        + .39 * glow((a - .64) / .30, (b - .06) / .39)
                        + .32 * glow((a - .22) / .34, (b - .85) / .28)
                        + .28 * glow((a - .97) / .27, (b - .76) / .38));
            }
        }
        return mesh;
    }

    private static double glow(double x, double y) {
        return Math.exp(-x * x - y * y);
    }

    private Bitmap backgroundFor(int position, int color) {
        Bitmap cached = backgrounds.get(position);
        if (cached != null) return cached;
        // Keep bright yellow or green artwork from washing out white text.
        float gain = 1f - .28f * (float) androidx.core.graphics.ColorUtils.calculateLuminance(color);
        int[] pixels = new int[MESH.length];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = androidx.core.graphics.ColorUtils.blendARGB(0xff080910, color, MESH[i] * gain);
        }
        Bitmap result = Bitmap.createBitmap(pixels, MESH_W, MESH_H, Bitmap.Config.ARGB_8888);
        backgrounds.put(position, result);
        return result;
    }

    private float fadeProgress() {
        if (previous == null) return 1f;
        float t = Math.max(0f, Math.min(1f,
                (android.os.SystemClock.uptimeMillis() - fadeStart) / (float) FADE_MS));
        return t * t * (3f - 2f * t);
    }

    private void changeBackground(int position) {
        int color = apps.ambientColorAt(position);
        Bitmap next = backgroundFor(position, color);
        if (next == backdrop) return;
        if (animate && backdrop != null && isShown()) {
            // Capture the current blend when another key arrives mid-transition.
            float t = fadeProgress();
            if (t >= 1f) {
                previous = backdrop;
            } else if (t > 0f) {
                Bitmap mixed = Bitmap.createBitmap(backdrop.getWidth(), backdrop.getHeight(),
                        Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(mixed);
                backgroundPaint.setAlpha(255);
                c.drawBitmap(previous, 0, 0, backgroundPaint);
                backgroundPaint.setAlpha(Math.round(t * 255));
                c.drawBitmap(backdrop, 0, 0, backgroundPaint);
                previous = mixed;
            }
            fromAccent = androidx.core.graphics.ColorUtils.blendARGB(fromAccent, accent, t);
            fadeStart = android.os.SystemClock.uptimeMillis() + SETTLE_MS;
        } else {
            previous = null;
        }
        accent = color;
        backdrop = next;
    }

    private void update(boolean changed) {
        if (changed && !order.isEmpty()) {
            int p = at(0);
            long now = android.os.SystemClock.uptimeMillis();
            if (animate && zone == DIAL && !heroTitle.isEmpty() && !heroTitle.equals(apps.labelAt(p))) {
                // Repeated keys during fade-out only replace the pending destination.
                if (now - titleStart >= OUT_MS) {
                    outgoingAlpha = titleAlpha(now - titleStart);
                    titleStart = now;
                }
            } else {
                selectTitle(p);
                titleStart = now - OUT_MS - IN_MS;
            }
            changeBackground(p);
            pendingSelection = apps.keyAt(p);
            removeCallbacks(saveSelection);
            postDelayed(saveSelection, 450);
        }
        String label = zone == BAR ? (cursor == 0 ? networkLabel : TOOLS[cursor]) : order.isEmpty() ? "Settings"
                : apps.labelAt(at(0));
        setContentDescription(label);
        invalidate();
    }

    boolean handle(KeyEvent event) {
        int key = event.getKeyCode();
        if (launchArt != null) {
            if (key == KeyEvent.KEYCODE_BACK && launchKey != null) cancelOpening();
            return true;
        }
        boolean ok = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                || key == KeyEvent.KEYCODE_NUMPAD_ENTER;
        // Consume Menu outside All apps too: the hidden stock layout also handles it.
        if (key == KeyEvent.KEYCODE_MENU) {
            if (zone == GRID && event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0 && edit == BROWSE)
                openOptions();
            return true;
        }
        if (!ok && key != KeyEvent.KEYCODE_BACK && key != KeyEvent.KEYCODE_DPAD_UP
                && key != KeyEvent.KEYCODE_DPAD_DOWN && key != KeyEvent.KEYCODE_DPAD_LEFT
                && key != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
        if (ok && event.getAction() == KeyEvent.ACTION_UP) {
            boolean launch = pressed && !event.isCanceled();
            cancelPress();
            if (launch) {
                if (zone == DIAL && visible.isEmpty()) {
                    zone = GRID;
                    animateGrid();
                    update(false);
                } else openApp(at(0));
            }
            return true;
        }
        if (event.getAction() != KeyEvent.ACTION_DOWN || order.isEmpty()) return true;
        if (ok) {
            if (event.getRepeatCount() != 0) {
                if (event.isLongPress()) beginEdit();
                return true;
            }
            if (zone == BAR) buttons[cursor].performClick();
            else if (edit == SELECT) toggleHome();
            else if (edit == OPTIONS) chooseOption();
            else if (edit == MOVE) {
                saveOrder();
                edit = BROWSE;
                invalidate();
            } else {
                pressed = true;
                postDelayed(hold, 550);
            }
            return true;
        }
        cancelPress();
        int oldIndex = index, oldZone = zone;
        if (key == KeyEvent.KEYCODE_BACK) {
            if (edit == MOVE) saveOrder();
            edit = BROWSE;
            zone = DIAL;
            rebuildVisible();
        } else if (zone == GRID) {
            if (edit == OPTIONS) {
                int step = key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1;
                option = Math.floorMod(option + step, 4);
                invalidate();
                return true;
            }
            int target = neighbor(key);
            if (edit == MOVE) {
                order.add(target, order.remove(index));
                index = target;
                rebuildVisible();
            } else index = target;
        } else if (zone == BAR) {
            if (key == KeyEvent.KEYCODE_DPAD_LEFT && cursor > 0) cursor--;
            if (key == KeyEvent.KEYCODE_DPAD_LEFT && cursor == 0) restartNetworkScroll();
            if (key == KeyEvent.KEYCODE_DPAD_RIGHT && ++cursor >= buttons.length) zone = DIAL;
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) zone = DIAL;
        } else if (key == KeyEvent.KEYCODE_DPAD_LEFT) {
            zone = BAR;
            cursor = 0;
            restartNetworkScroll();
        } else if (key == KeyEvent.KEYCODE_DPAD_RIGHT && !order.isEmpty()) {
            zone = GRID;
        } else if (!order.isEmpty()) {
            int direction = key == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1;
            zone = DIAL;
            if (visible.isEmpty()) return true;
            index = visible.get(Math.floorMod(visible.indexOf(index) + direction, visible.size()));
            if (animate && visible.size() > 1) {
                motion.cancel();
                // The index moved one slot. Preserve the old fractional position even
                // when the previous transition hasn't reached its destination.
                scrollDirection = direction;
                offset += direction;
                motion.setDuration(Math.round(260 + 200 * Math.min(1f, Math.abs(offset))));
                motion.setFloatValues(offset, 0);
                motion.start();
            }
        }
        if ((oldZone == GRID) != (zone == GRID)) animateGrid();
        update(index != oldIndex && edit != MOVE);
        return true;
    }

    private void animateGrid() {
        restartNetworkScroll();
        expand.cancel();
        float target = zone == GRID ? 1f : 0f;
        if (animate) {
            expand.setDuration(Math.round(220 + 320 * Math.min(1f, Math.abs(target - expansion))));
            expand.setFloatValues(expansion, target);
            expand.start();
        } else expansion = target;
    }

    private void text(String s, float x, float y, float size, float width, int color, boolean heavy) {
        paint.setColor(faded(color));
        paint.setTypeface(heavy ? bold : regular);
        paint.setTextSize(size);
        float w = paint.measureText(s);
        if (w > width) paint.setTextSize(size * width / w);
        canvas.drawText(s, x, y, paint);
    }

    private Canvas canvas;
    private void panel(float x, float y, float w, float h, float radius, int color) {
        paint.setColor(faded(color));
        canvas.drawRoundRect(x, y, x + w, y + h, radius, radius, paint);
    }

    private int faded(int color) {
        return opacity == 1f ? color : (color & 0xffffff) | (Math.round(Color.alpha(color) * opacity) << 24);
    }

    // Clip only once per banner shape. Subsequent frames just scale and tint a texture.
    private Bitmap tileImage(int pos, boolean grid) {
        int key = 2 * pos + (grid ? 1 : 0);
        Bitmap cached = tiles.get(key);
        if (cached != null) return cached;
        int width = grid ? 256 : DIAL_WIDTH, height = grid ? 144 : DIAL_HEIGHT;
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas target = new Canvas(result);
        Drawable art = apps.artworkAt(pos);
        float ratio = art.getIntrinsicWidth() / (float) Math.max(1, art.getIntrinsicHeight());
        float h = ratio > 1.25f ? Math.max(height, width / ratio) : height * .76f;
        float w = h * ratio;
        art.copyBounds(saved);
        art.setBounds(Math.round((width-w)/2), Math.round((height-h)/2),
                Math.round((width+w)/2), Math.round((height+h)/2));
        path.reset();
        path.addRoundRect(0, 0, width, height, height*.16f, height*.16f, Path.Direction.CW);
        target.clipPath(path);
        target.drawColor(0xff18191f);
        art.draw(target);
        art.setBounds(saved);
        tiles.put(key, result);
        return result;
    }

    private void tile(int pos, float cx, float cy, float width, float height, boolean focused) {
        float radius = height * .16f;
        float x = cx - width / 2, y = cy - height / 2;
        // Stroke the rim so fading artwork never composites over a solid white plate.
        paint.setStyle(Paint.Style.STROKE);
        if (focused) {
            paint.setStrokeWidth(3);
            panel(x-3.5f, y-3.5f, width+7, height+7, radius+3.5f, Color.WHITE);
        }
        paint.setStrokeWidth(2);
        panel(x-1, y-1, width+2, height+2, radius+1, focused ? 0xff141419 : 0x38ffffff);
        paint.setStyle(Paint.Style.FILL);
        if (apps.artworkAt(pos) == null) {
            panel(x, y, width, height, radius, 0xff18191f);
            text(apps.labelAt(pos), x + 12, cy + 6, 20, width - 24, Color.WHITE, true);
            return;
        }
        Bitmap image = tileImage(pos, width < 300);
        box.set(x, y, x + width, y + height);
        imagePaint.setAlpha(Math.round(255 * opacity));
        canvas.drawBitmap(image, null, box, imagePaint);
    }

    private void openApp(int pos) {
        Drawable art = apps.artworkAt(pos);
        if (!animate || !ValueAnimator.areAnimatorsEnabled() || art == null
                || art.getIntrinsicWidth() <= 0 || art.getIntrinsicHeight() <= 0) {
            apps.launchAt(pos, false);
            return;
        }
        motion.cancel();
        expand.cancel();
        float cx, cy, w, h;
        if (zone == GRID) {
            int row = Math.min(index / COLS, VISIBLE_ROWS - 1);
            cx = gridX(index) + stage.width() * (1 - expansion);
            cy = gridY(row);
            w = GRID_FOCUS_WIDTH;
            h = w * 9 / 16;
        } else {
            cx = DIAL_X - stage.width() * expansion;
            cy = dialY(offset);
            float scale = dialScale(offset);
            w = DIAL_WIDTH * scale;
            h = DIAL_HEIGHT * scale;
        }
        launchBounds.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        // Freeze the outgoing UI once. It only shrinks and fades during the zoom.
        if (launchScene == null) launchScene = Bitmap.createBitmap(800, 450, Bitmap.Config.ARGB_8888);
        Canvas scene = new Canvas(launchScene);
        scene.scale(launchScene.getWidth() / stage.width(), launchScene.getHeight() / stage.height());
        drawScene(scene);
        launchScene.prepareToDraw();
        prepareOpening(art);
        launchKey = apps.keyAt(pos);
        opening.start();
    }

    private void cancelOpening() {
        if (launchArt == null) return;
        removeCallbacks(resetOpening);
        opening.cancel();
        launchKey = null;
        launchArt = null;
        launchPaint.setShader(null);
        launchProgress = offset = 0;
        expansion = zone == GRID ? 1 : 0;
        invalidate();
    }

    // Rasterize once at banner resolution. The GPU can then draw a single rounded
    // rectangle without rebuilding a full-screen clip mask on every frame.
    private static final int ART_WIDTH = 480, ART_HEIGHT = 270;

    private void prepareOpening(Drawable art) {
        Bitmap texture = Bitmap.createBitmap(ART_WIDTH, ART_HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas target = new Canvas(texture);
        target.drawColor(0xff18191f);
        float ratio = art.getIntrinsicWidth() / (float) art.getIntrinsicHeight();
        launchIcon = ratio <= 1.25f;
        float h = launchIcon ? ART_HEIGHT * .76f : Math.max(ART_HEIGHT, ART_WIDTH / ratio);
        float w = h * ratio;
        art.copyBounds(saved);
        art.setBounds(Math.round((ART_WIDTH - w) / 2), Math.round((ART_HEIGHT - h) / 2),
                Math.round((ART_WIDTH + w) / 2), Math.round((ART_HEIGHT + h) / 2));
        art.draw(target);
        art.setBounds(saved);
        launchArt = new BitmapShader(texture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        launchPaint.setShader(launchArt);
    }

    private void drawOpening() {
        float t = launchProgress;
        // Lead with the horizontal edges. The height and corners catch up as the
        // card settles, while the artwork keeps its aspect ratio throughout.
        float stretch = t * (1 - t);
        float x = t + .26f * stretch, y = t - .18f * stretch;
        float left = launchBounds.left * (1 - x), top = launchBounds.top * (1 - y);
        float w = launchBounds.width() * (1 - x) + stage.width() * x;
        float h = launchBounds.height() * (1 - y) + stage.height() * y;
        float radius = launchBounds.height() * .16f * (1 - t * t) + 100 * stretch;
        float scale = launchIcon ? launchBounds.height() * (1 + .6f * t) / ART_HEIGHT
                : Math.max(w / ART_WIDTH, h / ART_HEIGHT);
        launchMatrix.setScale(scale, scale);
        launchMatrix.postTranslate(left + (w - ART_WIDTH * scale) / 2, top + (h - ART_HEIGHT * scale) / 2);
        launchArt.setLocalMatrix(launchMatrix);
        canvas.drawColor(0xff080910);
        // Finish fading the scene before the artwork becomes translucent.
        final float handoff = .64f;
        if (launchScene != null && t < handoff) {
            float inset = .075f * t;
            box.set(launchBounds.centerX() * inset, launchBounds.centerY() * inset,
                    stage.width() - (stage.width() - launchBounds.centerX()) * inset,
                    stage.height() - (stage.height() - launchBounds.centerY()) * inset);
            scenePaint.setAlpha(Math.round(255 * (1 - ease(t / handoff))));
            canvas.drawBitmap(launchScene, null, box, scenePaint);
        }
        launchPaint.setAlpha(255 - Math.round(200 * ease((t - handoff) / (1 - handoff))));
        canvas.drawRoundRect(left, top, left + w, top + h, radius, radius, launchPaint);
    }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(getWidth()/1280f, getHeight()/720f);
        if (launchArt != null) {
            canvas = c;
            drawOpening();
            canvas = null;
        } else drawScene(c);
        c.restore();
    }

    private void drawScene(Canvas c) {
        canvas = c;
        if (backdrop == null) c.drawColor(0xff080910);
        else {
            float t = fadeProgress();
            Bitmap frame = backdrop;
            if (t < 1f) {
                frame = previous;
                if (t > 0f) {
                    backgroundPaint.setAlpha(255);
                    mixer.drawBitmap(previous, 0, 0, backgroundPaint);
                    backgroundPaint.setAlpha(Math.round(255 * t));
                    mixer.drawBitmap(backdrop, 0, 0, backgroundPaint);
                    frame = blend;
                }
                postInvalidateOnAnimation();
            } else previous = null;
            backgroundPaint.setAlpha(255);
            c.drawBitmap(frame, null, stage, backgroundPaint);
        }

        // Slide both pages over the shared backdrop, including the Home controls.
        c.save();
        c.translate(-stage.width() * expansion, 0);
        if (expansion < 1f) drawHome();
        if (expansion > 0f && !order.isEmpty()) {
            c.translate(stage.width(), 0);
            drawGrid();
        }
        c.restore();
        canvas = null;
    }

    // The translucent fill lets the mesh show through the lens.
    private final Paint glass = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Shader glassFill = new LinearGradient(60, 500, 144, 667,
            new int[]{0x38ffffff, 0x16ffffff, 0x09ffffff, 0x21ffffff},
            new float[]{0, .42f, .78f, 1}, Shader.TileMode.CLAMP);
    private final Shader glassRim = new LinearGradient(60, 509, 260, 780,
            new int[]{0xe6ffffff, 0x40ffffff, 0x16ffffff, 0x8affffff},
            new float[]{0, .23f, .62f, 1}, Shader.TileMode.MIRROR);
    private final Shader glassLight = new RadialGradient(116, 490, 215,
            0x28ffffff, 0x00ffffff, Shader.TileMode.CLAMP);

    private void drawClockGlass(float right) {
        // Layer the soft shadow outside the lower edge and a narrow highlight inside it.
        glass.setStyle(Paint.Style.FILL);
        glass.setShader(null);
        for (int i = 1; i <= 5; i++) {
            glass.setColor(0x05000000);
            canvas.drawRoundRect(60 - i, 510 + i, right + i, 654 + 3*i, 42 + i, 42 + i, glass);
        }
        glass.setColor(Color.WHITE);
        glass.setShader(glassFill);
        canvas.drawRoundRect(60, 506, right, 652, 42, 42, glass);
        glass.setShader(glassLight);
        canvas.drawRoundRect(60, 506, right, 652, 42, 42, glass);
        glass.setStyle(Paint.Style.STROKE);
        glass.setStrokeWidth(5);
        glass.setShader(glassFill);
        canvas.drawRoundRect(64, 510, right - 4, 648, 38, 38, glass);
        glass.setStrokeWidth(1.6f);
        glass.setShader(glassRim);
        canvas.drawRoundRect(60, 506, right, 652, 42, 42, glass);
    }

    private void drawClock() {
        drawClockGlass(678 + (meridiem.isEmpty() ? 0 : 68));
        canvas.save();
        canvas.translate(34, -6);
        int tint = androidx.core.graphics.ColorUtils.blendARGB(fromAccent, accent, fadeProgress());
        int highlight = androidx.core.graphics.ColorUtils.blendARGB(tint, Color.WHITE, .65f);
        // Fixed digit cells keep the divider still even with localized fallback glyphs.
        float x = 57;
        for (int i = 0; i < clock.length(); i++) {
            float width = i == 2 ? 34 : 54;
            // Saira's colon sits at lowercase height. Center it against the taller digits.
            canvas.drawText(clock, i, i + 1, x + width / 2, i == 2 ? 610 : 619, clockPaint);
            x += width;
        }
        if (!meridiem.isEmpty()) {
            text(meridiem, x + 8, 620, 19, 60, highlight, true);
            x += 68;
        }
        panel(x + 22, 555, 2, 59, 1, 0x42ffffff);
        x += 50;
        paint.setLetterSpacing(.14f);
        text(weekday, x, 574, 17, 252, highlight, true);
        paint.setLetterSpacing(0);
        text(date, x - 1, 613, 30, 252, Color.WHITE, false);
        canvas.restore();
    }

    void setNetworkLabel(String label) {
        if (networkLabel.equals(label)) return;
        networkLabel = label;
        float labelWidth = networkPaint.measureText(label);
        wifiWidth = LABEL_X + Math.min(MAX_LABEL_WIDTH, (int) Math.ceil(labelWidth)) + LABEL_END_PADDING;
        layoutToolIcons();
        networkOverflow = labelWidth - MAX_LABEL_WIDTH;
        networkPreview = networkOverflow > 0
                ? TextUtils.ellipsize(label, networkPaint, MAX_LABEL_WIDTH, TextUtils.TruncateAt.END).toString()
                : label;
        if (zone == BAR && cursor == 0) setContentDescription(label);
        restartNetworkScroll();
        invalidate();
    }

    // One pass on Home entry, network change or Wi-Fi focus. Sleep through both pauses.
    private void restartNetworkScroll() {
        removeCallbacks(redrawNetwork);
        removeCallbacks(finishNetworkScroll);
        scrollStart = 0;
        if (animate && networkOverflow > 0 && zone != GRID && getWindowVisibility() == VISIBLE) {
            scrollStart = SystemClock.uptimeMillis() + 1800;
            postDelayed(redrawNetwork, 1800);
            postDelayed(finishNetworkScroll, 1800 + networkScrollDuration() + 1200);
        }
    }

    private long networkScrollDuration() {
        return Math.max(900, Math.round(networkOverflow * 25));
    }

    private void drawNetworkLabel(boolean active) {
        float x = TOOLS_X + LABEL_X;
        float baseline = TOOLS_Y + (TOOL_SIZE - networkPaint.ascent() - networkPaint.descent()) / 2;
        networkPaint.setColor(faded(active ? Color.BLACK : Color.WHITE));
        long elapsed = SystemClock.uptimeMillis() - scrollStart;
        if (scrollStart == 0 || elapsed < 0) {
            canvas.drawText(networkPreview, x, baseline, networkPaint);
            return;
        }
        float duration = networkScrollDuration();
        float distance = networkOverflow * Math.min(1f, elapsed / duration);
        canvas.save();
        canvas.clipRect(x, TOOLS_Y, x + MAX_LABEL_WIDTH, TOOLS_Y + TOOL_SIZE);
        canvas.drawText(networkLabel, x - distance, baseline, networkPaint);
        canvas.restore();
        if (elapsed < duration) postInvalidateOnAnimation();
    }

    private void drawHome() {
        text(getResources().getString(R.string.elengi_name), 60, 68, 26, 125, Color.WHITE, true);
        for (int i = 0; i < buttons.length; i++) {
            boolean active = zone == BAR && cursor == i;
            panel(toolX(i), TOOLS_Y, i == 0 ? wifiWidth : TOOL_SIZE, TOOL_SIZE, TOOL_SIZE / 2f,
                    active ? Color.WHITE : 0x1bffffff);
            toolIcons[i].setTint(active ? Color.BLACK : Color.WHITE);
            toolIcons[i].draw(canvas);
            if (i == 0) drawNetworkLabel(active);
        }
        drawClock();
        if (order.isEmpty()) return;
        if (!visible.isEmpty()) drawDial();
        else {
            text("Choose your apps", 60, 315, 56, 740, Color.WHITE, true);
            text("Hold OK to choose apps for Home.", 60, 375, 23, 740, 0xccffffff, false);
        }
        // A narrow handle at the right edge points toward the full grid.
        panel(1237, DIAL_Y - 44, 34, 88, 17, 0x26ffffff);
        paint.setColor(faded(0xdfffffff));
        paint.setStrokeWidth(3);
        canvas.drawLine(1250, DIAL_Y - 10, 1259, DIAL_Y, paint);
        canvas.drawLine(1259, DIAL_Y, 1250, DIAL_Y + 10, paint);
    }

    private static float gridX(int i) { return 190 + 300 * (i % COLS); }
    private static float gridY(int row) { return 158 + 209 * row; }

    private void drawGrid() {
        int start = Math.max(0, index / COLS - VISIBLE_ROWS + 1) * COLS;
        int end = Math.min(order.size(), start + COLS * VISIBLE_ROWS);
        text(edit == SELECT ? "Apps on Home" : "All apps", 54, 53, 30, 350, Color.WHITE, true);
        paint.setTextAlign(Paint.Align.RIGHT);
        if (edit == OPTIONS) {
            String[] labels = {"Move", visible.contains(index) ? "Hide from Home" : "Show on Home",
                    visible.size() == order.size() ? "Deselect all" : "Select all", "Done"};
            paint.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < labels.length; i++) {
                float x = 473 + i*205;
                panel(x - 96, 18, 192, 49, 24, option == i ? Color.WHITE : 0x22ffffff);
                text(labels[i], x, 49, 18, 174, option == i ? Color.BLACK : Color.WHITE, true);
            }
        } else {
            text(edit == SELECT ? "OK to check or uncheck     Back to finish"
                    : edit == MOVE ? "Use arrows to move     OK to save" : "Hold OK to move     Back to collapse",
                    1226, 51, 18, 630, 0xccffffff, false);
        }
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = start; i < end; i++) {
            boolean focus = index == i;
            float cx = gridX(i), cy = gridY((i - start) / COLS);
            float width = focus ? GRID_FOCUS_WIDTH : 272;
            if (focus && edit == MOVE) panel(cx-150, cy-88, 300, 176, 31, 0xff50cfcc);
            tile(order.get(i), cx, cy, width, width * 9 / 16, focus);
            if (edit == SELECT || edit == OPTIONS || !visible.contains(i)) {
                paint.setColor(faded(0xf0181b23));
                canvas.drawCircle(cx+106, cy-52, 15, paint);
                paint.setStrokeWidth(3);
                paint.setColor(faded(Color.WHITE));
                if (visible.contains(i)) {
                    canvas.drawLine(cx+99, cy-52, cx+104, cy-47, paint);
                    canvas.drawLine(cx+104, cy-47, cx+113, cy-57, paint);
                } else if (edit != SELECT) canvas.drawLine(cx+99, cy-52, cx+113, cy-52, paint);
            }
            text(apps.labelAt(order.get(i)), cx, cy + 109, 19, 272,
                    focus ? Color.WHITE : 0xb9ffffff, focus);
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private String description(String pkg) {
        switch (pkg) {
            case "com.netflix.ninja": return "Watch movies and series, or pick up where you left off in Netflix.";
            case "org.smarttube.stable": return "Browse videos, subscriptions and playlists in SmartTube.";
            case "com.google.android.youtube.tvmusic": return "Listen to music, playlists and live performances.";
            case "com.google.android.youtube.tv": return "Watch videos, live streams and your subscriptions.";
            case "com.lagradost.cloudstream3": return "Browse your library and installed providers in CloudStream.";
            case "com.android.vending": return "Find apps and games for your TV and manage updates.";
            case "com.android.tv.settings":
            case "com.google.android.tv.settings": return "Adjust picture, sound, network and device settings.";
            case "com.alphainventor.filemanager": return "Browse local files, USB drives and network storage.";
            default:
                if (heroTitle.equals("MultiMediaPlayer")) return "Play videos, music and photos from connected storage.";
                return "";
        }
    }

    private void selectTitle(int p) {
        heroTitle = apps.labelAt(p);
        heroPackage = apps.packageAt(p);
        heroDetail = description(heroPackage == null ? "" : heroPackage);
        long when = LastOpened.get(getContext(), heroPackage);
        lastOpened = when > 0 ? "Last opened   " + LastOpened.describe(getContext(), when) : "";
    }

    // One damped oscillation, normalized so both endpoints have zero velocity
    // and the final frame lands exactly on the target.
    private static float spring(float t, double damping) {
        if (t <= 0f || t >= 1f) return t;
        double frequency = 2 * Math.PI;
        double phase = frequency * t;
        double response = 1 - Math.exp(-damping * t)
                * (Math.cos(phase) + damping / frequency * Math.sin(phase));
        return (float) (response / (1 - Math.exp(-damping)));
    }

    private static float ease(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f*t);
    }

    // Fade through a single text layer to keep overlapping letters off screen.
    private float titleAlpha(long elapsed) {
        return elapsed < OUT_MS ? outgoingAlpha * (1 - ease(elapsed / (float) OUT_MS))
                : ease((elapsed - OUT_MS) / (float) IN_MS);
    }

    private void drawTitle() {
        long elapsed = android.os.SystemClock.uptimeMillis() - titleStart;
        if (elapsed >= OUT_MS && !heroTitle.equals(apps.labelAt(at(0)))) selectTitle(at(0));
        float alpha = titleAlpha(elapsed);
        if (alpha < 1f) postInvalidateOnAnimation();
        float shift = elapsed < OUT_MS ? -10 * scrollDirection * (1 - alpha)
                : 34 * Math.max(-1f, Math.min(1f, offset));
        int white = (Math.round(255 * alpha) << 24) | 0xffffff;
        int muted = (Math.round(190 * alpha) << 24) | 0xffffff;
        float detailsY = DIAL_Y - 1 + shift;
        text(heroTitle, 56, detailsY, 76, 735, white, true);
        if (!heroDetail.isEmpty()) {
            detailsY += 47;
            text(heroDetail, 61, detailsY, 22, 704, muted, false);
        }
        if (!lastOpened.isEmpty()) {
            detailsY += 33;
            text(lastOpened, 61, detailsY, 17, 660, muted, false);
        }
    }

    private static float dialY(float d) {
        return DIAL_Y + 194 * d - 30 * Math.max(0, d - 1);
    }

    private static float dialScale(float d) {
        return 1 - .20f * Math.min(1, Math.abs(d)) - .12f * Math.max(0, d - 1);
    }

    private void drawDial() {
        panel(61, DIAL_Y - 93, 10, 20, 5, androidx.core.graphics.ColorUtils.blendARGB(fromAccent, accent, fadeProgress()));
        text("YOUR APPS", 84, DIAL_Y - 77, 15, 140, 0xddffffff, true);
        drawTitle();

        // Keep the focus at the top, with up to two smaller previews below.
        int slots = Math.min(3, visible.size());
        int first = (int) Math.floor(-offset);
        for (int delta = first; delta <= first + slots; delta++) {
            float d = delta + offset;
            if (d <= -1 || d >= slots) continue;
            float depth = Math.max(0, d);
            float scale = dialScale(d);
            float y = dialY(d);
            float parentOpacity = opacity;
            opacity *= (1 - .32f * Math.min(2, depth)) * ease(1 + d) * ease(slots - d);
            canvas.save();
            canvas.translate(DIAL_X, y);
            canvas.scale(scale, scale);
            tile(at(delta), 0, 0, DIAL_WIDTH, DIAL_HEIGHT, delta == 0 && zone == DIAL);
            canvas.restore();
            opacity = parentOpacity;
        }
    }
}

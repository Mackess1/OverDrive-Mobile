package com.overdrive.remote.alive;

import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.alive.Blocks.Block;
import com.overdrive.remote.ux.Page;

import java.util.ArrayDeque;
import java.util.Arrays;

final class MyHomeEdit extends Page {
    final MainActivity act;
    final MyHome preview;
    final ArrayDeque<Blocks> undo = new ArrayDeque<>();
    Blocks design;
    int selected = -1;
    ScrollView scroll;
    Grid grid;
    LinearLayout bar;

    MyHomeEdit(MainActivity m) {
        super(m);
        act = m;
        preview = new MyHome(m);
        preview.preview = true;
        preview.snap = OdCmd.snap(m);
        Blocks saved = Blocks.load(m);
        design = saved == null ? MyHome.template(0) : saved.copy();
    }

    @Override public String getTitle() { return Tr.ts("Edit Home"); }
    int dp(float n) { return OdKit.dp(act, n); }
    Block current() { return design.list.get(selected); }
    boolean animations() { return ValueAnimator.areAnimatorsEnabled(); }
    void say(String s) { Tr.makeText(act, s, Toast.LENGTH_SHORT).show(); }

    @Override public View build() {
        LinearLayout page = OdKit.col(act);
        scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(dp(14), dp(10), dp(14), dp(12));
        scroll.setClipToPadding(false);
        grid = new Grid();
        scroll.addView(grid, new ScrollView.LayoutParams(-1, -2));
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        bar = OdKit.col(act);
        float r = dp(22);
        GradientDrawable bg = OdKit.box(act, Th.CARD, 0);
        bg.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
        bar.setBackground(bg);
        // MainActivity already insets its page container.
        bar.setPadding(dp(8), dp(8), dp(8), dp(12));
        page.addView(bar, -1, -2);
        tools();
        return page;
    }

    @Override public void onHidden() { if (grid != null) grid.cancelGesture(); }

    void select(int i) {
        selected = i;
        grid.outline = null;
        for (int k = 0; k < grid.getChildCount(); k++) grid.getChildAt(k).setSelected(k == i);
        tools();
        grid.invalidate();
    }

    void save(Blocks next, int index) {
        if (undo.size() == 40) undo.removeFirst();
        undo.addLast(design);
        restore(next, index);
    }

    void restore(Blocks next, int index) {
        design = next;
        design.save(act);
        selected = index;
        grid.rebuild();
        tools();
    }

    interface Change { void apply(Block b); }
    void change(Change edit) {
        Blocks next = design.copy();
        Block b = next.list.get(selected);
        edit.apply(b);
        next.place(b, b.x, b.y);
        save(next, selected);
    }

    void delete(int i) {
        Blocks next = design.copy();
        next.list.remove(i);
        save(next, -1);
    }

    boolean room() {
        if (design.list.size() < Blocks.MAX) return true;
        say("That's the most blocks a page can hold.");
        return false;
    }

    void add(Block b) {
        if (!room()) return;
        Blocks next = design.copy();
        next.add(b);
        save(next, next.list.size() - 1);
        reveal();
    }

    void reveal() {
        grid.post(() -> {
            if (selected < 0) return;
            Block b = current();
            int top = Math.round(b.y * grid.cell), bottom = Math.round((b.y + b.h) * grid.cell);
            int height = scroll.getHeight() - scroll.getPaddingTop() - scroll.getPaddingBottom();
            int y = Math.min(top, Math.max(scroll.getScrollY(), bottom - height));
            if (animations()) scroll.smoothScrollTo(0, y); else scroll.scrollTo(0, y);
        });
    }

    String name(Block b) {
        String label = MyHome.nameOf(b);
        return label.isEmpty() ? Tr.ts("Block") : label;
    }

    static final String[] ACTIONS = {"Move up", "Move down", "Move left", "Move right", "Bigger", "Smaller", "Delete"};
    static final int FIRST = 0x7f0f7100;

    void accessible(int i, int action) {
        if (action == 6) { delete(i); return; }
        Blocks next = design.copy();
        Block b = next.list.get(i);
        int x = b.x, y = b.y;
        switch (action) {
            case 0: y--; break;
            case 1: y++; break;
            case 2: x--; break;
            case 3: x++; break;
            case 4: Blocks.resize(b, Math.min(8 - x, b.w + 1), b.h + 1); break;
            case 5: Blocks.resize(b, b.w - 1, b.h - 1); break;
        }
        next.place(b, x, y);
        if (same(b, design.list.get(i))) return;
        save(next, i);
        reveal();
        grid.post(() -> {
            if (selected == i && i < grid.getChildCount()) {
                View v = grid.getChildAt(i);
                v.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                v.announceForAccessibility(v.getContentDescription());
            }
        });
    }

    static boolean same(Block a, Block b) {
        return a.x == b.x && a.y == b.y && a.w == b.w && a.h == b.h && a.corner == b.corner && Arrays.equals(a.cells, b.cells);
    }

    String place(int x, int y) { return Tr.ts("column") + " " + (x + 1) + ", " + Tr.ts("row") + " " + (y + 1); }

    final class Piece extends FrameLayout {
        final int index;
        Piece(int i, Block b) {
            super(act);
            index = i;
            setFocusable(true);
            setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
            setOnClickListener(v -> select(index));
            setSelected(i == selected);
            picture(b);
        }
        void picture(Block b) {
            removeAllViews();
            View v = preview.blockView(b, grid.cell, false);
            v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            addView(v, -1, -1);
            setContentDescription(name(b) + ", " + place(b.x, b.y) + ", " + b.w + " " + Tr.ts("by") + " " + b.h);
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            for (int i = 0; i < ACTIONS.length; i++) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(FIRST + i, Tr.ts(ACTIONS[i])));
        }
        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            if (action < FIRST || action >= FIRST + ACTIONS.length) return super.performAccessibilityAction(action, args);
            accessible(index, action - FIRST);
            return true;
        }
    }

    final class Grid extends ViewGroup {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int slop = ViewConfiguration.get(act).getScaledTouchSlop();
        float cell, downX, downY, fingerX, fingerY;
        int hit = -1, lastX, lastY;
        boolean handle, pending, dragging;
        Blocks trial;
        Path outline;
        final Runnable hold = () -> {
            if (pending && hit >= 0) {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                begin();
            }
        };

        Grid() {
            super(act);
            setLayoutDirection(LAYOUT_DIRECTION_LTR);
            setWillNotDraw(false);
            setClipChildren(false);
        }

        Blocks shown() { return trial == null ? design : trial; }
        int edge(int i) { return Math.round(i * cell); }

        void rebuild() {
            removeAllViews();
            if (cell > 0) for (int i = 0; i < design.list.size(); i++) addView(new Piece(i, design.list.get(i)));
            outline = null;
            requestLayout();
            invalidate();
        }

        @Override protected void onMeasure(int ws, int hs) {
            int width = MeasureSpec.getSize(ws);
            if (width > 0 && cell != width / 8f) {
                cancelGesture();
                cell = width / 8f;
                rebuild();
            }
            for (int i = 0; i < getChildCount(); i++) {
                Block b = shown().list.get(i);
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(edge(b.x + b.w) - edge(b.x), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(edge(b.y + b.h) - edge(b.y), MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(width, edge(Math.max(design.rows(), shown().rows()) + 6));
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int bottom) {
            for (int i = 0; i < getChildCount(); i++) {
                Block b = shown().list.get(i);
                View v = getChildAt(i);
                int x = edge(b.x), y = edge(b.y);
                boolean slide = dragging && i != hit && animations() && v.isLaidOut() && (v.getLeft() != x || v.getTop() != y);
                float oldX = v.getX(), oldY = v.getY();
                v.layout(x, y, edge(b.x + b.w), edge(b.y + b.h));
                if (slide) {
                    v.animate().cancel();
                    v.setTranslationX(oldX - x);
                    v.setTranslationY(oldY - y);
                    v.animate().translationX(0).translationY(0).setDuration(120).start();
                }
            }
            if (dragging) follow();
        }

        @Override protected void onDraw(Canvas c) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(Th.veil(0x35));
            if (cell <= 0) return;
            android.graphics.Rect clip = c.getClipBounds();
            for (int j = Math.max(0, (int)(clip.top / cell)); j <= clip.bottom / cell; j++)
                for (int i = 0; i <= 8; i++) c.drawCircle(edge(i), edge(j), dp(1), p);
            if (dragging) border(c, true);
        }

        void border(Canvas c, boolean ghost) {
            Block b = shown().list.get(selected);
            if (outline == null) outline = MyHome.outline(b, cell, dp(3), dp(MyHome.radius(b)));
            c.save();
            c.translate(edge(b.x), edge(b.y));
            if (ghost) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(OdKit.alpha(Th.ACCENT, 60));
                c.drawPath(outline, p);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setColor(Th.ACCENT);
            c.drawPath(outline, p);
            c.restore();
        }

        float hx(Block b) { return edge(b.x + b.w); }
        float hy(Block b) { return edge(b.y + b.h); }

        @Override protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            if (selected < 0 || cell <= 0) return;
            if (!dragging || handle) border(c, false);
            if (dragging && !handle) return;
            Block b = shown().list.get(selected);
            float x = Math.min(hx(b), getWidth() - dp(14)), y = hy(b);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Th.ACCENT);
            c.drawCircle(x, y, dp(14), p);
            p.setColor(Th.ON_ACCENT);
            p.setStrokeWidth(dp(2));
            c.drawLine(x - dp(5), y + dp(5), x + dp(5), y - dp(5), p);
            for (int sign : new int[]{-1, 1}) {
                float a = x + sign * dp(5), z = y - sign * dp(5);
                c.drawLine(a, z, a - sign * dp(5), z, p);
                c.drawLine(a, z, a, z + sign * dp(5), p);
            }
        }

        int at(float x, float y) {
            int col = (int)Math.floor(x / cell), row = (int)Math.floor(y / cell);
            for (int i = 0; i < design.list.size(); i++) if (design.list.get(i).at(col, row)) return i;
            return -1;
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            float x = e.getX(), y = e.getY();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    cancelGesture();
                    downX = fingerX = x;
                    downY = y;
                    fingerY = y - scroll.getScrollY();
                    handle = selected >= 0 && Math.abs(x - Math.min(hx(current()), getWidth() - dp(22))) <= dp(22) && Math.abs(y - hy(current())) <= dp(22);
                    hit = handle ? selected : at(x, y);
                    pending = true;
                    if (hit >= 0 && hit == selected) requestDisallowInterceptTouchEvent(true);
                    if (hit >= 0) postDelayed(hold, 250);
                    break;
                case MotionEvent.ACTION_MOVE:
                case MotionEvent.ACTION_UP:
                    fingerX = x;
                    fingerY = y - scroll.getScrollY();
                    if (pending && Math.hypot(x - downX, y - downY) > slop) {
                        if (hit >= 0 && hit == selected) begin();
                        else { pending = false; removeCallbacks(hold); }
                    }
                    if (dragging) move();
                    if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                        int i = hit;
                        boolean tap = pending;
                        Blocks result = trial;
                        boolean changed = dragging && !same(result.list.get(i), design.list.get(i));
                        finish();
                        if (changed) save(result, i);
                        else if (result != null) rebuild();
                        else if (tap && i < 0) select(-1);
                        else if (tap) getChildAt(i).performClick();
                    }
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_CANCEL: cancelGesture(); break;
            }
            return true;
        }

        void begin() {
            removeCallbacks(hold);
            pending = false;
            dragging = true;
            requestDisallowInterceptTouchEvent(true);
            trial = design.copy();
            select(hit);
            lastX = lastY = Integer.MIN_VALUE;
            View v = getChildAt(hit);
            v.setTranslationZ(dp(6));
            if (animations()) { v.setScaleX(1.03f); v.setScaleY(1.03f); }
            v.setAlpha(.84f);
            move();
            postOnAnimation(autoScroll);
        }

        void follow() {
            if (handle) return;
            Block b = current();
            View v = getChildAt(hit);
            v.setX(edge(b.x) + fingerX - downX);
            v.setY(edge(b.y) + fingerY + scroll.getScrollY() - downY);
        }

        void move() {
            int dx = Math.round((fingerX - downX) / cell), dy = Math.round((fingerY + scroll.getScrollY() - downY) / cell);
            follow();
            if (dx == lastX && dy == lastY) return;
            lastX = dx; lastY = dy;
            // Replaying from the saved layout lets displaced neighbours return when the finger moves back.
            Blocks next = design.copy();
            Block b = next.list.get(hit);
            int x = b.x, y = b.y;
            if (handle) Blocks.resize(b, Math.min(8 - x, b.w + dx), Math.min(Blocks.ROWS - y, b.h + dy));
            next.place(b, handle ? x : x + dx, handle ? y : y + dy);
            if (!same(b, trial.list.get(hit))) {
                trial = next;
                if (handle) ((Piece)getChildAt(hit)).picture(b);
                outline = null;
                requestLayout();
                invalidate();
            }
        }

        final Runnable autoScroll = new Runnable() {
            public void run() {
                if (!dragging) return;
                float y = fingerY + scroll.getPaddingTop(), margin = dp(52);
                float amount = y < margin ? y - margin : Math.max(0, y + margin - scroll.getHeight());
                int old = scroll.getScrollY();
                if (amount != 0) scroll.scrollBy(0, Math.round(Math.max(-dp(12), Math.min(dp(12), amount * .24f))));
                if (old != scroll.getScrollY()) move();
                postOnAnimation(this);
            }
        };

        void finish() {
            removeCallbacks(hold);
            removeCallbacks(autoScroll);
            pending = dragging = handle = false;
            hit = -1;
            trial = null;
            outline = null;
            requestDisallowInterceptTouchEvent(false);
        }

        void cancelGesture() {
            boolean reset = dragging;
            finish();
            if (reset) rebuild();
        }

        @Override protected void onDetachedFromWindow() { cancelGesture(); super.onDetachedFromWindow(); }
    }

    TextView button(String label, boolean primary, Runnable click) {
        TextView t = OdKit.button(act, Tr.ts(label), primary, v -> click.run());
        t.setContentDescription(t.getText());
        t.setPadding(dp(8), dp(4), dp(8), dp(4));
        t.setMinWidth(dp(44));
        return t;
    }

    TextView undoButton() {
        TextView t = button("Undo", false, () -> { if (!undo.isEmpty()) restore(undo.removeLast(), -1); });
        t.setTextSize(13);
        t.setPadding(dp(14), dp(4), dp(14), dp(4));
        t.setEnabled(!undo.isEmpty());
        t.setAlpha(undo.isEmpty() ? .4f : 1f);
        return t;
    }

    void tools() {
        bar.removeAllViews();
        if (selected < 0) {
            LinearLayout row = OdKit.row(act);
            bar.addView(row, -1, -2);
            TextView back = undoButton();
            TextView start = button("Start from", false, this::templates);
            for (TextView t : new TextView[]{button("+ Add", true, this::tray), back, start, button("Done", false, act::pop)}) {
                t.setTextSize(13);
                t.setPadding(dp(3), dp(4), dp(3), dp(4));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, t == start ? 1.45f : 1);
                lp.setMarginStart(dp(3)); lp.setMarginEnd(dp(3));
                row.addView(t, lp);
            }
            return;
        }
        Block b = current();
        LinearLayout heading = OdKit.row(act);
        TextView label = OdKit.num(act, name(b), 16, Th.TEXT);
        label.setSingleLine();
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        heading.addView(undoButton(), -2, dp(44));
        TextView close = button("✕", false, () -> select(-1));
        close.setContentDescription(Tr.ts("Deselect"));
        LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(dp(44), dp(44));
        xl.setMarginStart(dp(8));
        heading.addView(close, xl);
        heading.setPadding(dp(10), 0, 0, 0);
        bar.addView(heading);
        HorizontalScrollView strip = new HorizontalScrollView(act);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout row = OdKit.row(act);
        strip.addView(row);
        bar.addView(strip);
        if ("btn".equals(b.kind) || "cam".equals(b.kind) || "seat".equals(b.kind)) tool(row, "↗", "Does", () -> does(b, false));
        tool(row, "●", "Colour", this::colours);
        tool(row, "◐", "Look", () -> options("Look", new String[]{"Solid", "Tinted", "Outline", "None"}, b.fill, n -> change(v -> v.fill = n)));
        tool(row, "▢", "Corners", () -> options("Corners", new String[]{"Square", "Soft", "Round", "Circle"}, b.corner < Blocks.FIGURE ? b.corner : -1, n -> change(v -> v.corner = n)));
        tool(row, "◩", "Shape", this::shapes);
        tool(row, "Aa", "Text", this::text);
        tool(row, "⧉", "Copy", () -> add(b.copy()));
        tool(row, "−", "Delete", () -> delete(selected));
    }

    void tool(LinearLayout row, String icon, String title, Runnable click) {
        TextView t = button(title, false, click);
        t.setBackground(null);
        android.text.SpannableString s = new android.text.SpannableString(icon + "\n" + Tr.ts(title));
        s.setSpan(new android.text.style.RelativeSizeSpan("Aa".equals(icon) ? 1.3f : 1.7f), 0, icon.length(), 0);
        t.setText(s);
        t.setTextSize(14);
        t.setMinWidth(dp(70));
        t.setMinHeight(dp(60));
        row.addView(t);
    }

    interface Pick { void choose(int index); }
    AlertDialog.Builder dialog(String title) {
        return new AlertDialog.Builder(act, android.R.style.Theme_Material_Dialog_Alert).setTitle(Tr.ts(title)).setNegativeButton(Tr.ts("Cancel"), null);
    }

    void options(String title, String[] choices, int checked, Pick pick) {
        String[] labels = new String[choices.length];
        for (int i = 0; i < choices.length; i++) labels[i] = Tr.ts(choices[i]);
        Tr.show(dialog(title).setSingleChoiceItems(labels, checked, (d, i) -> {
            d.dismiss();
            if (i != checked) pick.choose(i);
        }));
    }

    void does(Block b, boolean adding) {
        boolean button = "btn".equals(b.kind);
        int count = button ? MyHome.ACTS.length : "cam".equals(b.kind) ? 5 : 4;
        String[] labels = new String[count], ids = new String[count];
        int checked = -1;
        for (int i = 0; i < count; i++) {
            Block item = b.copy();
            item.label = "";
            item.arg = ids[i] = button ? MyHome.ACTS[i].id : String.valueOf(i);
            labels[i] = name(item);
            if (button && item.arg.startsWith("cool")) labels[i] += " · " + Units.tempU(ClimatePresets.temp(act, MyHome.indexOfPreset(MyHome.ACTS[i])));
            if (ids[i].equals(b.arg.isEmpty() ? button ? "doors" : "0" : b.arg)) checked = i;
        }
        Tr.show(dialog("Does").setSingleChoiceItems(labels, adding ? -1 : checked, (d, i) -> {
            d.dismiss();
            if (adding) { b.arg = ids[i]; add(b); }
            else if (!b.arg.equals(ids[i])) change(v -> v.arg = ids[i]);
        }));
    }

    LinearLayout panel() {
        LinearLayout col = OdKit.col(act);
        col.setPadding(dp(16), dp(8), dp(16), dp(12));
        return col;
    }

    ScrollView wrap(View content) {
        ScrollView s = new ScrollView(act);
        s.addView(content);
        return s;
    }

    void tray() {
        if (!room()) return;
        Dialog sheet = new Dialog(act, android.R.style.Theme_Material_NoActionBar);
        LinearLayout root = panel();
        root.setBackgroundColor(Th.BG);
        LinearLayout header = OdKit.row(act);
        header.addView(OdKit.title(act, Tr.ts("Add a block")), new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = button("✕", false, sheet::dismiss);
        close.setContentDescription(Tr.ts("Close"));
        header.addView(close, dp(44), dp(44));
        root.addView(header);
        LinearLayout list = OdKit.col(act);
        root.addView(wrap(list), new LinearLayout.LayoutParams(-1, 0, 1));
        String group = "";
        for (MyHome.Kind k : MyHome.KINDS) {
            if (!group.equals(k.group)) {
                group = k.group;
                list.addView(OdKit.num(act, Tr.ts(group), 16, Th.ACCENT), OdKit.lpTop(act, -1, -2, 16));
            }
            Block b = new Block();
            b.kind = k.id;
            Blocks.resize(b, k.w, k.h);
            float cell = Math.min(dp(32), Math.min(dp(120) / (float)b.w, dp(82) / (float)b.h));
            if (k.h == 1) { Blocks.resize(b, 4, 1); cell = dp(30); }
            FrameLayout picture = new FrameLayout(act);
            picture.addView(preview.blockView(b, cell, false), new FrameLayout.LayoutParams(Math.round(cell * b.w), Math.round(cell * b.h), Gravity.CENTER));
            entry(list, picture, Tr.ts(k.name), () -> {
                sheet.dismiss();
                Blocks.resize(b, k.w, k.h);
                if ("btn".equals(k.id)) does(b, true); else add(b);
            });
        }
        sheet.setContentView(root);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(dp(16) + in.getSystemWindowInsetLeft(), dp(8) + in.getSystemWindowInsetTop(),
                dp(16) + in.getSystemWindowInsetRight(), dp(12) + in.getSystemWindowInsetBottom());
            return in;
        });
        sheet.show();
        sheet.getWindow().setLayout(-1, -1);
    }

    void entry(LinearLayout list, View picture, String title, Runnable click) {
        LinearLayout row = OdKit.row(act);
        row.setBackground(OdKit.box(act, Th.veil(0x0D), 16));
        row.setPadding(dp(6), dp(6), dp(10), dp(6));
        row.setMinimumHeight(dp(52));
        row.setContentDescription(title);
        row.setFocusable(true);
        row.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        row.setOnClickListener(v -> click.run());
        if (picture != null) {
            picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            row.addView(picture, dp(120), dp(84));
        }
        TextView t = OdKit.body(act, title, 15, Th.TEXT);
        t.setPadding(dp(10), 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        list.addView(row, OdKit.lpTop(act, -1, -2, 6));
    }

    void templates() {
        LinearLayout list = panel();
        AlertDialog d = Tr.create(dialog("Start from").setView(wrap(list)));
        for (int i = 0; i <= MyHome.TEMPLATES.length; i++) {
            boolean empty = i == MyHome.TEMPLATES.length;
            Blocks next = empty ? new Blocks() : MyHome.template(i);
            View picture = new View(act) {
                final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas c) {
                    float cell = Math.min(getWidth() / 8f, getHeight() / (float)Math.max(1, next.rows()));
                    c.translate((getWidth() - cell * 8) / 2, 0);
                    for (Block b : next.list) {
                        c.save();
                        c.translate(b.x * cell, b.y * cell);
                        p.setColor(b.color == 0 ? Th.veil(0x55) : b.color);
                        c.drawPath(MyHome.outline(b, cell, cell * .06f, cell * MyHome.radius(b) / 44), p);
                        c.restore();
                    }
                }
            };
            entry(list, empty ? null : picture, Tr.ts(empty ? "Empty page" : MyHome.TEMPLATES[i]), () -> {
                d.dismiss();
                Runnable replace = () -> { save(next, -1); scroll.scrollTo(0, 0); };
                if (design.list.isEmpty()) replace.run();
                else OdCmd.confirm(act, "Replace your page?", "Undo brings it back.", "Replace", replace);
            });
        }
        d.show();
    }

    void colours() {
        LinearLayout list = panel();
        AlertDialog d = Tr.create(dialog("Colour").setView(wrap(list)));
        int old = current().color;
        Pick choose = color -> { d.dismiss(); if (old != color) change(b -> b.color = color); };
        list.addView(button("Theme", old == 0, () -> choose.choose(0)));
        list.addView(button("Accent", old == Th.ACCENT, () -> choose.choose(Th.ACCENT)), OdKit.lpTop(act, -1, -2, 6));
        int[] colors = {0xFF14283A, 0xFF40566B, 0xFFBBC7D4, 0xFFF5F5ED, 0xFF185C75, 0xFF008578, 0xFF97E2D0,
            0xFF92C95C, 0xFFFFCB81, 0xFFF6814B, 0xFFE04A56, 0xFFD98BC5, 0xFF987AE8, 0xFF4B86E8};
        LinearLayout row = null;
        for (int i = 0; i < colors.length; i++) {
            if (i % 4 == 0) { row = OdKit.row(act); list.addView(row, OdKit.lpTop(act, -1, -2, 6)); }
            int color = colors[i];
            FrameLayout cell = new FrameLayout(act);
            cell.setContentDescription(Tr.ts("Colour") + " " + CustomThemePage.hex(color));
            cell.setSelected(old == color);
            cell.setFocusable(true);
            cell.setOnClickListener(v -> choose.choose(color));
            TextView dot = OdKit.num(act, color == old ? "✓" : "", 18, Th.contrast(color, 0xFFFFFFFF) > 4.5 ? 0xFFFFFFFF : 0xFF111111);
            dot.setGravity(Gravity.CENTER);
            dot.setBackground(OdKit.outline(act, color, Th.veil(0x44), 22));
            cell.addView(dot, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER));
            row.addView(cell, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        list.addView(button("Any colour", false, () -> {
            d.dismiss();
            CustomThemePage.ColorPick.show(act, Tr.ts("Any colour"), old == 0 ? Th.CARD : old, c -> choose.choose(c));
        }), OdKit.lpTop(act, -1, -2, 8));
        d.show();
    }

    void text() {
        Block b = current();
        LinearLayout col = panel();
        EditText label = new EditText(act);
        label.setSingleLine();
        label.setFilters(new InputFilter[]{new InputFilter.LengthFilter(30)});
        label.setHint(Tr.ts("Label"));
        label.setContentDescription(Tr.ts("Label"));
        label.setText(b.label);
        label.setTextColor(Th.TEXT);
        label.setHintTextColor(Th.SUB);
        label.setMinHeight(dp(48));
        col.addView(label);
        Switch hide = new Switch(act);
        hide.setText(Tr.ts("Hide the name"));
        hide.setContentDescription(hide.getText());
        hide.setChecked(b.hideLabel);
        hide.setTextColor(Th.TEXT);
        hide.setMinHeight(dp(48));
        col.addView(hide);
        col.addView(OdKit.body(act, Tr.ts("Size of text and icon"), 13, Th.SUB), OdKit.lpTop(act, -1, -2, 8));
        RadioGroup sizes = new RadioGroup(act);
        String[] names = {"Small", "Normal", "Large"};
        for (int i = 0; i < names.length; i++) {
            RadioButton choice = new RadioButton(act);
            choice.setId(View.generateViewId());
            choice.setText(Tr.ts(names[i]));
            choice.setContentDescription(choice.getText());
            choice.setTextColor(Th.TEXT);
            choice.setMinHeight(dp(44));
            sizes.addView(choice);
            if (i == b.size) sizes.check(choice.getId());
        }
        col.addView(sizes);
        Tr.show(dialog("Text").setView(wrap(col)).setPositiveButton(Tr.ts("Done"), (d, which) -> {
            int size = sizes.indexOfChild(sizes.findViewById(sizes.getCheckedRadioButtonId()));
            String value = label.getText().toString().trim();
            if (!value.equals(b.label) || hide.isChecked() != b.hideLabel || size != b.size)
                change(v -> { v.label = value; v.hideLabel = hide.isChecked(); v.size = size; });
        }));
    }

    static final String[] SHAPES = {"Full", "L", "L", "L", "L", "T", "T", "T", "T", "U", "Plus", "Steps"};

    static boolean[] mask(int type, int w, int h) {
        boolean[] cells = new boolean[w * h];
        int turn = type >= 1 && type <= 8 ? (type - 1) % 4 : 0;
        int cols = turn % 2 == 0 ? w : h, rows = turn % 2 == 0 ? h : w;
        int arm = Math.max(1, cols / 3), cap = Math.max(1, rows / 3);
        for (int i = 0; i < cells.length; i++) {
            int x = i % w, y = i / w;
            int u = turn == 0 ? x : turn == 1 ? y : turn == 2 ? w - 1 - x : h - 1 - y;
            int v = turn == 0 ? y : turn == 1 ? w - 1 - x : turn == 2 ? h - 1 - y : x;
            boolean middle = u >= (cols - arm) / 2 && u < (cols - arm) / 2 + arm;
            if (type == 0) cells[i] = true;
            else if (type <= 4) cells[i] = u < arm || v >= rows - cap;
            else if (type <= 8) cells[i] = v < cap || middle;
            else if (type == 9) cells[i] = u < arm || u >= cols - arm || v >= rows - cap;
            else if (type == 10) cells[i] = middle || v >= (rows - cap) / 2 && v < (rows - cap) / 2 + cap;
            else cells[i] = u * rows < (v + 1) * cols;
        }
        return cells;
    }

    void shapes() {
        Block original = current();
        Block base = original.copy();
        if (base.w < 2 || base.h < 2) Blocks.resize(base, 3, 3);
        if (base.corner >= 3) base.corner = 1;
        LinearLayout col = panel();
        AlertDialog d = Tr.create(dialog("Shape").setView(wrap(col)).setPositiveButton(Tr.ts("Done"), null).setNegativeButton(null, null));
        LinearLayout row = null;
        java.util.Set<String> seen = new java.util.HashSet<>();
        // Circle and the figures come first after Full, then the puzzle pieces.
        int figures = Blocks.FIGURES.length + 1;
        for (int k = 0; k < SHAPES.length + figures; k++) {
            int figure = k >= 1 && k <= figures ? k + 2 : 0, i = k == 0 || figure > 0 ? 0 : k - figures;
            // T, U and plus need three squares each way, L and steps two.
            int least = figure > 0 ? 2 : i == 0 ? 1 : i <= 4 || i == 11 ? 2 : 3;
            Block choice = original.copy();
            choice.cells = Blocks.full(choice.w, choice.h);
            Blocks.resize(choice, Math.max(least, choice.w), Math.max(least, choice.h));
            choice.cells = mask(i, choice.w, choice.h);
            choice.corner = figure > 0 ? figure : base.corner;
            if (!seen.add(figure + " " + choice.w + Arrays.toString(choice.cells))) continue;
            if (seen.size() % 4 == 1) { row = OdKit.row(act); col.addView(row); }
            View sample = new View(act) {
                final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas c) {
                    float unit = Math.min((getWidth() - dp(10)) / (float)choice.w, (getHeight() - dp(10)) / (float)choice.h);
                    c.translate((getWidth() - unit * choice.w) / 2, (getHeight() - unit * choice.h) / 2);
                    paint.setColor(Th.ACCENT);
                    c.drawPath(MyHome.outline(choice, unit, unit * .04f, unit * .14f), paint);
                }
            };
            sample.setContentDescription(Tr.ts(figure == 3 ? "Circle" : figure > 3 ? Blocks.FIGURES[figure - Blocks.FIGURE] : SHAPES[i]) + (i >= 1 && i <= 8 ? " " + (i - 1) % 4 * 90 + "°" : ""));
            sample.setFocusable(true);
            sample.setOnClickListener(v -> {
                d.dismiss();
                applyShape(choice, choice.cells);
            });
            row.addView(sample, new LinearLayout.LayoutParams(0, dp(54), 1));
        }
        HorizontalScrollView strip = new HorizontalScrollView(act);
        strip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        LinearLayout squares = OdKit.col(act);
        squares.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        strip.addView(squares);
        col.addView(strip, OdKit.lpTop(act, -1, -2, 16));
        // Keep the original editing bounds so a trimmed edge can be switched back on.
        boolean[] cells = base.cells.clone();
        for (int i = 0; i < cells.length; i++) {
            if (i % base.w == 0) { row = OdKit.row(act); squares.addView(row); }
            int n = i;
            TextView square = new TextView(act);
            square.setGravity(Gravity.CENTER);
            square.setContentDescription(place(i % base.w, i / base.w));
            square.setFocusable(true);
            Runnable paint = () -> {
                square.setSelected(cells[n]);
                square.setText(cells[n] ? "✓" : "");
                square.setTextColor(Th.ON_ACCENT);
                square.setBackground(OdKit.outline(act, cells[n] ? Th.ACCENT : Th.veil(0x0C), Th.veil(0x55), 9));
            };
            paint.run();
            square.setOnClickListener(v -> {
                cells[n] = !cells[n];
                if (!applyShape(base, cells)) cells[n] = !cells[n];
                paint.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            row.addView(square, lp);
        }
        d.show();
    }

    boolean applyShape(Block base, boolean[] cells) {
        Block b = base.copy();
        if (!Blocks.shape(b, cells)) { say("Every square has to touch another."); return false; }
        Blocks next = design.copy();
        next.list.set(selected, b);
        next.place(b, b.x, b.y);
        if (!same(current(), b)) save(next, selected);
        return true;
    }
}

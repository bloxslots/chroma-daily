package com.chromadaily.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Random;

/**
 * Chroma Daily — see a color for 3 seconds, rebuild it from memory.
 * Five colors a day, identical for everyone, with a shareable emoji result.
 * UI is built in code using only framework widgets (no dependencies).
 */
public class MainActivity extends Activity {

    private static final int BG = 0xFF0E0E12;
    private static final int MUTED = 0xFF8A8A99;
    private static final long LAUNCH_EPOCH_DAY = LocalDate.of(2026, 12, 1).toEpochDay();
    private static final int MEMORIZE_SECONDS = 3;
    // Replace with your real listing once published.
    private static final String STORE_LINK = "https://play.google.com/store/apps/details?id=com.chromadaily.app";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout root;
    private SharedPreferences prefs;

    private int[] targets;
    private int[] guesses;
    private double[] scores;
    private int round;
    private boolean isDaily;

    // ---------- lifecycle ----------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("chroma", MODE_PRIVATE);
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        // Android 15+ draws edge-to-edge: keep content clear of the status and navigation bars.
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 33) {
            // Android 13+ back gesture (required for predictive back when targeting API 36).
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        }
        showHome();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() { // Android 8–12
        handleBack();
    }

    private void handleBack() {
        handler.removeCallbacksAndMessages(null);
        if (targets != null) showHome(); // leave a game in progress
        else finish();
    }

    private long puzzleNumber() {
        return LocalDate.now().toEpochDay() - LAUNCH_EPOCH_DAY + 1;
    }

    // ---------- screens ----------

    private void showHome() {
        targets = null;
        root.removeAllViews();
        root.setBackgroundColor(BG);
        setBars(BG);

        LinearLayout col = column();
        col.setPadding(dp(32), dp(48), dp(32), dp(40));

        LinearLayout tiles = new LinearLayout(this);
        tiles.setGravity(Gravity.CENTER);
        int[] today = ColorMath.dailyColors(puzzleNumber());
        for (int c : today) {
            View t = new View(this);
            t.setBackground(rounded(0xFF000000 | c, dp(8)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(dp(4), 0, dp(4), 0);
            tiles.addView(t, lp);
        }
        // Today's colors stay hidden until you've played.
        if (!playedToday()) for (int i = 0; i < tiles.getChildCount(); i++)
            tiles.getChildAt(i).setBackground(rounded(0xFF26262E, dp(8)));
        col.addView(tiles);

        col.addView(spacer(28));
        col.addView(text("Chroma", 52, Color.WHITE, true));
        col.addView(text("DAILY  #" + puzzleNumber(), 15, MUTED, true));
        col.addView(spacer(24));
        col.addView(text("See a color for 3 seconds.\nRebuild it from memory.\nFive colors. Same for everyone.", 17, 0xFFCFCFDA, false));
        col.addView(spacer(40));

        if (playedToday()) {
            col.addView(text(prefs.getString("lastEmoji", ""), 30, Color.WHITE, false));
            col.addView(text(String.format(Locale.US, "%.1f / 50", prefs.getFloat("lastScore", 0f)), 22, Color.WHITE, true));
            col.addView(spacer(16));
            col.addView(primaryButton("Share today's result", v -> share(prefs.getFloat("lastScore", 0f), prefs.getString("lastEmoji", ""))));
            col.addView(spacer(10));
            col.addView(text("Next puzzle at midnight", 14, MUTED, false));
        } else {
            col.addView(primaryButton("Play today's colors", v -> startGame(true)));
        }
        col.addView(spacer(12));
        col.addView(secondaryButton("Practice (unlimited)", v -> startGame(false)));
        col.addView(spacer(36));

        LinearLayout stats = new LinearLayout(this);
        stats.setGravity(Gravity.CENTER);
        stats.addView(stat(String.valueOf(currentStreak()), "streak"));
        stats.addView(stat(String.valueOf(prefs.getInt("played", 0)), "played"));
        stats.addView(stat(String.format(Locale.US, "%.1f", prefs.getFloat("best", 0f)), "best"));
        col.addView(stats);

        root.addView(scroll(col));
    }

    private void startGame(boolean daily) {
        isDaily = daily;
        targets = daily ? ColorMath.dailyColors(puzzleNumber()) : ColorMath.randomColors(new Random());
        guesses = new int[ColorMath.ROUNDS];
        scores = new double[ColorMath.ROUNDS];
        round = 0;
        showMemorize();
    }

    private void showMemorize() {
        root.removeAllViews();
        int c = 0xFF000000 | targets[round];
        int fg = ColorMath.contrastText(targets[round]);
        root.setBackgroundColor(c);
        setBars(c);

        LinearLayout col = column();
        col.addView(text("ROUND " + (round + 1) + " / " + ColorMath.ROUNDS, 15, fg, true));
        col.addView(spacer(8));
        col.addView(text("Memorize this color", 18, fg, false));
        col.addView(spacer(40));
        TextView count = text(String.valueOf(MEMORIZE_SECONDS), 120, fg, true);
        col.addView(count);
        root.addView(col, matchParent());

        for (int i = 1; i <= MEMORIZE_SECONDS; i++) {
            final int remaining = MEMORIZE_SECONDS - i;
            handler.postDelayed(() -> {
                if (remaining > 0) count.setText(String.valueOf(remaining));
                else showRecreate();
            }, i * 1000L);
        }
    }

    private void showRecreate() {
        root.removeAllViews();
        root.setBackgroundColor(BG);
        setBars(BG);

        final float[] hsb = {180f, 0.5f, 0.5f};

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        View swatch = new View(this);
        col.addView(swatch, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout panel = column();
        panel.setPadding(dp(28), dp(20), dp(28), dp(28));
        panel.addView(text("ROUND " + (round + 1) + " / " + ColorMath.ROUNDS + "  ·  rebuild it", 14, MUTED, true));
        panel.addView(spacer(14));

        SeekBar hue = slider(360, 180);
        SeekBar sat = slider(100, 50);
        SeekBar bri = slider(100, 50);
        GradientDrawable satTrack = track(new int[]{0, 0});
        GradientDrawable briTrack = track(new int[]{0, 0});
        int[] rainbow = new int[13];
        for (int i = 0; i <= 12; i++) rainbow[i] = 0xFF000000 | ColorMath.hsbToRgb(i * 30f, 1f, 1f);
        styleSlider(hue, track(rainbow));
        styleSlider(sat, satTrack);
        styleSlider(bri, briTrack);

        Runnable refresh = () -> {
            int cur = 0xFF000000 | ColorMath.hsbToRgb(hsb[0], hsb[1], hsb[2]);
            swatch.setBackgroundColor(cur);
            setBars(cur);
            satTrack.setColors(new int[]{0xFF000000 | ColorMath.hsbToRgb(hsb[0], 0f, hsb[2]),
                    0xFF000000 | ColorMath.hsbToRgb(hsb[0], 1f, hsb[2])});
            briTrack.setColors(new int[]{0xFF000000,
                    0xFF000000 | ColorMath.hsbToRgb(hsb[0], hsb[1], 1f)});
        };
        SeekBar.OnSeekBarChangeListener l = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                hsb[0] = hue.getProgress();
                hsb[1] = sat.getProgress() / 100f;
                hsb[2] = bri.getProgress() / 100f;
                refresh.run();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        };
        hue.setOnSeekBarChangeListener(l);
        sat.setOnSeekBarChangeListener(l);
        bri.setOnSeekBarChangeListener(l);
        refresh.run();

        panel.addView(label("HUE"));     panel.addView(hue);
        panel.addView(label("SATURATION")); panel.addView(sat);
        panel.addView(label("BRIGHTNESS")); panel.addView(bri);
        panel.addView(spacer(20));
        panel.addView(primaryButton("Lock it in", v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            guesses[round] = ColorMath.hsbToRgb(hsb[0], hsb[1], hsb[2]);
            scores[round] = ColorMath.score(targets[round], guesses[round]);
            showRoundResult();
        }));
        col.addView(panel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(col, matchParent());
    }

    private void showRoundResult() {
        root.removeAllViews();
        int t = 0xFF000000 | targets[round];
        int g = 0xFF000000 | guesses[round];
        setBars(t);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        col.addView(half(t, "ORIGINAL", targets[round], true), new LinearLayout.LayoutParams(-1, 0, 1f));
        col.addView(half(g, "YOURS", guesses[round], false), new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(col, matchParent());

        LinearLayout card = column();
        card.setBackground(rounded(BG, dp(24)));
        card.setPadding(dp(28), dp(20), dp(28), dp(20));
        card.addView(text(String.format(Locale.US, "%.1f", scores[round]), 56, Color.WHITE, true));
        card.addView(text(ColorMath.remark(scores[round]), 16, 0xFFCFCFDA, false));
        card.addView(spacer(14));
        boolean last = round == ColorMath.ROUNDS - 1;
        card.addView(primaryButton(last ? "See results" : "Next color", v -> {
            round++;
            if (round < ColorMath.ROUNDS) showMemorize(); else showFinal();
        }));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(280), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, lp);
    }

    private void showFinal() {
        double total = 0;
        StringBuilder em = new StringBuilder();
        for (double s : scores) { total += s; em.append(ColorMath.emoji(s)); }
        total = Math.round(total * 10.0) / 10.0;
        if (isDaily) recordDaily((float) total, em.toString());

        root.removeAllViews();
        root.setBackgroundColor(BG);
        setBars(BG);
        LinearLayout col = column();
        col.setPadding(dp(32), dp(48), dp(32), dp(40));
        col.addView(text(isDaily ? "DAILY  #" + puzzleNumber() : "PRACTICE", 15, MUTED, true));
        col.addView(spacer(12));
        col.addView(text(String.format(Locale.US, "%.1f", total), 84, Color.WHITE, true));
        col.addView(text("out of 50", 16, MUTED, false));
        col.addView(spacer(18));
        col.addView(text(em.toString(), 34, Color.WHITE, false));
        col.addView(spacer(10));
        col.addView(text(ColorMath.finalRemark(total), 18, 0xFFCFCFDA, false));
        col.addView(spacer(24));

        // Strip of target vs guess pairs
        LinearLayout pairs = new LinearLayout(this);
        pairs.setGravity(Gravity.CENTER);
        for (int i = 0; i < ColorMath.ROUNDS; i++) {
            LinearLayout p = new LinearLayout(this);
            p.setOrientation(LinearLayout.VERTICAL);
            View a = new View(this); a.setBackground(roundedTop(0xFF000000 | targets[i], dp(8)));
            View b = new View(this); b.setBackground(roundedBottom(0xFF000000 | guesses[i], dp(8)));
            p.addView(a, new LinearLayout.LayoutParams(dp(46), dp(40)));
            p.addView(b, new LinearLayout.LayoutParams(dp(46), dp(40)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(dp(4), 0, dp(4), 0);
            pairs.addView(p, lp);
        }
        col.addView(pairs);
        col.addView(spacer(32));

        final double fTotal = total;
        final String fEm = em.toString();
        col.addView(primaryButton(isDaily ? "Share result" : "Share score", v -> share((float) fTotal, fEm)));
        col.addView(spacer(12));
        if (!isDaily) col.addView(secondaryButton("Play again", v -> startGame(false)));
        if (!isDaily) col.addView(spacer(12));
        col.addView(secondaryButton("Home", v -> showHome()));
        if (isDaily) {
            col.addView(spacer(20));
            col.addView(text("🔥 " + currentStreak() + " day streak", 16, Color.WHITE, true));
        }
        root.addView(scroll(col));
    }

    // ---------- persistence ----------

    private boolean playedToday() {
        return prefs.getLong("lastDay", -1) == puzzleNumber();
    }

    private int currentStreak() {
        long last = prefs.getLong("lastDay", -1);
        long today = puzzleNumber();
        return (last == today || last == today - 1) ? prefs.getInt("streak", 0) : 0;
    }

    private void recordDaily(float total, String emoji) {
        long today = puzzleNumber();
        if (prefs.getLong("lastDay", -1) == today) return; // already counted
        int streak = prefs.getLong("lastDay", -1) == today - 1 ? prefs.getInt("streak", 0) + 1 : 1;
        prefs.edit()
                .putLong("lastDay", today)
                .putFloat("lastScore", total)
                .putString("lastEmoji", emoji)
                .putInt("streak", streak)
                .putInt("played", prefs.getInt("played", 0) + 1)
                .putFloat("best", Math.max(total, prefs.getFloat("best", 0f)))
                .apply();
    }

    // ---------- the viral loop ----------

    private void share(float total, String emoji) {
        String head = isDaily || targets == null
                ? "Chroma Daily #" + puzzleNumber()
                : "Chroma (practice)";
        String body = head + " 🎨 " + String.format(Locale.US, "%.1f/50", total) + "\n"
                + emoji + "\n"
                + (currentStreak() > 1 ? "🔥 " + currentStreak() + " day streak\n" : "")
                + "Can you beat me? " + STORE_LINK;
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, body);
        startActivity(Intent.createChooser(send, "Share your score"));
    }

    // ---------- view helpers ----------

    private View half(int color, String tag, int rgb, boolean top) {
        LinearLayout l = new LinearLayout(this);
        l.setBackgroundColor(color);
        l.setGravity((top ? Gravity.TOP : Gravity.BOTTOM) | Gravity.START);
        l.setPadding(dp(24), dp(20), dp(24), dp(20));
        int fg = ColorMath.contrastText(rgb);
        l.addView(text(tag + "   #" + String.format(Locale.US, "%06X", rgb), 13, fg, true));
        return l;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        return l;
    }

    private View scroll(View child) {
        android.widget.ScrollView s = new android.widget.ScrollView(this);
        s.setFillViewport(true);
        s.addView(child, new FrameLayout.LayoutParams(-1, -1));
        return s;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setLineSpacing(0, 1.15f);
        t.setTypeface(Typeface.create(bold ? "sans-serif-black" : "sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        if (bold && sp < 20) t.setLetterSpacing(0.12f);
        return t;
    }

    private TextView label(String s) {
        TextView t = text(s, 11, MUTED, true);
        t.setGravity(Gravity.START);
        t.setPadding(0, dp(12), 0, dp(6));
        t.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    private View stat(String value, String name) {
        LinearLayout l = column();
        l.addView(text(value, 26, Color.WHITE, true));
        l.addView(text(name.toUpperCase(Locale.US), 11, MUTED, true));
        l.setLayoutParams(new LinearLayout.LayoutParams(dp(92), -2));
        return l;
    }

    private View spacer(int dpH) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(dpH)));
        return v;
    }

    private Button primaryButton(String s, View.OnClickListener l) {
        Button b = baseButton(s, l);
        b.setBackground(rounded(Color.WHITE, dp(28)));
        b.setTextColor(0xFF111111);
        return b;
    }

    private Button secondaryButton(String s, View.OnClickListener l) {
        Button b = baseButton(s, l);
        GradientDrawable d = rounded(0x00000000, dp(28));
        d.setStroke(dp(2), 0xFF3A3A46);
        b.setBackground(d);
        b.setTextColor(Color.WHITE);
        return b;
    }

    private Button baseButton(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(56)));
        return b;
    }

    private SeekBar slider(int max, int start) {
        SeekBar s = new SeekBar(this);
        s.setMax(max);
        s.setProgress(start);
        s.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(36)));
        return s;
    }

    private GradientDrawable track(int[] colors) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors);
        g.setCornerRadius(dp(10));
        return g;
    }

    private void styleSlider(SeekBar s, GradientDrawable trackDrawable) {
        // Full-width gradient track; the transparent "progress" layer keeps the gradient visible.
        Drawable progress = new ClipDrawable(new GradientDrawable(), Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{trackDrawable, progress});
        ld.setId(0, android.R.id.background);
        ld.setId(1, android.R.id.progress);
        s.setProgressDrawable(ld);
        s.setMinHeight(dp(20));
        s.setMaxHeight(dp(20));
        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(Color.WHITE);
        thumb.setStroke(dp(3), 0xFF111111);
        thumb.setSize(dp(28), dp(28));
        s.setThumb(thumb);
        s.setSplitTrack(false);
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private GradientDrawable roundedTop(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    private GradientDrawable roundedBottom(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
        return g;
    }

    private FrameLayout.LayoutParams matchParent() {
        return new FrameLayout.LayoutParams(-1, -1);
    }

    @SuppressWarnings("deprecation")
    private void setBars(int color) {
        root.setBackgroundColor(color); // shows behind the system bars on edge-to-edge devices
        getWindow().setStatusBarColor(color);
        getWindow().setNavigationBarColor(color);
        int flags = 0;
        if (ColorMath.contrastText(color & 0xFFFFFF) != 0xFFFFFFFF) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}

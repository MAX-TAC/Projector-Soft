package dev.projectorsoft.tvsettings;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.VectorDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.widget.CheckedTextView;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Space;
import android.widget.Switch;
import android.widget.TextView;
import androidx.appcompat.widget.SwitchCompat;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroupAdapter;
import androidx.recyclerview.widget.RecyclerView;

/** Presentation only: retains every preference, listener, checked value and navigation target. */
final class NativeCardTheme {
    static final int PANEL_BACKGROUND_ARGB = 0xbf000000;
    static final int PANEL_RADIUS_DP = 24;
    static final int PANEL_INSET_DP = 24;
    static float panelElevation(Context context) {
        Context dialog=new ContextThemeWrapper(context,android.R.style.Theme_DeviceDefault_Dialog_Alert);
        TypedArray values=dialog.obtainStyledAttributes(new int[]{android.R.attr.windowElevation});
        try {float value=values.getDimension(0,dp(context,16));return value>0?value:dp(context,16);} finally {values.recycle();}
    }
    static final int ROW_RADIUS_DP = 14;
    // Private View tag keys use a namespace outside the stock 0x7f resource IDs.
    private static final int PANEL_TAG = 0x7e0d0801;
    private static final int ROW_TAG = 0x7e0d0802;
    private static final int TEXT_TAG = 0x7e0d0803;
    private static final int LIST_TAG = 0x7e0d0804;
    private static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final int[] DISABLED = {-android.R.attr.state_enabled};
    private static final int[] FOCUSED = {android.R.attr.state_focused};
    private static final int[] SELECTED = {android.R.attr.state_selected};
    private static final int[] PRESSED = {android.R.attr.state_pressed};
    private static final int[] CHECKED = {android.R.attr.state_checked};
    private static final int[] NORMAL = {};

    private NativeCardTheme() {}

    static int dp(Context context, int value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }

    static int resourceId(Context context, String name) {
        int id = context.getResources().getIdentifier(name, "id", "com.android.tv.settings");
        return id != 0 ? id : context.getResources().getIdentifier(name, "id", context.getPackageName());
    }

    static final class Palette {
        final int surface, text, secondary, accent, card;
        final ColorStateList primaryText, secondaryText, controls, tracks;

        Palette(int surface, int text, int secondary, int accent) {
            this.surface = surface;
            this.text = text;
            this.secondary = secondary;
            this.accent = accent;
            card = blend(surface, text, .075f);
            primaryText = rowText(text);
            secondaryText = rowText(secondary);
            controls = new ColorStateList(new int[][]{DISABLED, CHECKED, NORMAL},
                    new int[]{blend(surface, secondary, .45f), accent, secondary});
            tracks = new ColorStateList(new int[][]{DISABLED, CHECKED, NORMAL}, new int[]{
                    blend(surface, text, .12f), blend(surface, accent, .45f), blend(surface, text, .28f)});
        }

        private ColorStateList rowText(int normal) {
            return new ColorStateList(new int[][]{DISABLED, FOCUSED, SELECTED, PRESSED, NORMAL},
                    new int[]{blend(surface, normal, .45f), surface, surface, surface, normal});
        }

        GradientDrawable panel(Context context) {
            return shape(PANEL_BACKGROUND_ARGB, dp(context, PANEL_RADIUS_DP));
        }

        Drawable row(Context context) {
            StateListDrawable states = new StateListDrawable();
            states.addState(DISABLED, shape(card, dp(context, ROW_RADIUS_DP)));
            states.addState(FOCUSED, shape(text, dp(context, ROW_RADIUS_DP)));
            states.addState(SELECTED, shape(text, dp(context, ROW_RADIUS_DP)));
            states.addState(PRESSED, shape(text, dp(context, ROW_RADIUS_DP)));
            states.addState(NORMAL, shape(card, dp(context, ROW_RADIUS_DP)));
            // Space between the drawn cards without changing adapter positions or hit targets.
            return new InsetDrawable(states, 0, dp(context, 2), 0, dp(context, 2));
        }
    }

    static Palette palette(Context context) {
        boolean night = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean television = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION;
        // The exact PackageInstaller uses these DeviceDefault alert-dialog parents.
        // Resolve their attributes on this device, including the system resource overlays.
        // values-television in the exact installer explicitly selects Light, including TV night mode.
        android.content.res.Resources.Theme theme = context.getResources().newTheme();
        theme.applyStyle(night && !television
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert, true);
        // Start with the installer theme, not partially inherited Leanback color attributes.
        Context installer = new ContextThemeWrapper(context, theme);
        TypedArray values = installer.obtainStyledAttributes(new int[]{
                android.R.attr.colorBackgroundFloating, android.R.attr.colorBackground,
                android.R.attr.textColorPrimary, android.R.attr.textColorSecondary,
                android.R.attr.colorAccent});
        try {
            int background = values.getColor(1, night ? Color.DKGRAY : Color.WHITE);
            int surface = values.getColor(0, background);
            int text = values.getColor(2, night ? Color.WHITE : Color.BLACK);
            int secondary = values.getColor(3, blend(surface, text, .7f));
            return new Palette(surface, text, secondary, values.getColor(4, text));
        } finally {
            values.recycle();
        }
    }

    private static GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return shape;
    }

    /** The stock navigator animates View.backgroundColor. Keep its alpha/scroll animation,
     * while retaining the selected palette and rounded surface instead of restoring a square fill. */
    static final class RoundedSurface extends ColorDrawable {
        final int surface;
        final float radius;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        RoundedSurface(int color, float radius) {
            super(color);
            surface = color;
            this.radius = radius;
            super.setColor(color);
        }
        @Override public void setColor(int ignored) { super.setColor(surface); }
        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            paint.setColor(getColor());
            paint.setColorFilter(getColorFilter());
            canvas.drawRoundRect(bounds.left, bounds.top, bounds.right, bounds.bottom, radius, radius, paint);
        }
        @Override public void getOutline(Outline outline) { outline.setRoundRect(getBounds(), radius); outline.setAlpha(Color.alpha(surface)/255f); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static void transparentSurface(View view) {
        if (view.getBackground() instanceof RoundedSurface
                && ((RoundedSurface) view.getBackground()).surface == Color.TRANSPARENT) return;
        view.setBackground(new RoundedSurface(Color.TRANSPARENT, 0));
    }

    private static int blend(int background, int foreground, float amount) {
        return Color.rgb(Math.round(Color.red(background) * (1 - amount) + Color.red(foreground) * amount),
                Math.round(Color.green(background) * (1 - amount) + Color.green(foreground) * amount),
                Math.round(Color.blue(background) * (1 - amount) + Color.blue(foreground) * amount));
    }

    static boolean isPaneHost(View view) {
        return view != null && "com.android.tv.twopanelsettings.TwoPanelSettingsFrameLayout".equals(view.getClass().getName());
    }

    static void preparePaneHost(ViewGroup host) {
        if (host.getTag(PANEL_TAG) != null) return;
        transparentSurface(host);
        int end = Math.min(dp(host.getContext(), PANEL_INSET_DP), host.getPaddingStart() + host.getPaddingEnd());
        int start = host.getPaddingStart() + host.getPaddingEnd() - end;
        // Preserve the exact pane width AND the sum of its horizontal paddings.
        // The stock navigator computes scrolling from these pane dimensions.
        host.setPaddingRelative(start, 0, end, 0);
        host.setTag(PANEL_TAG, Boolean.TRUE);
    }

    static boolean isLeanbackPaneHost(View view) {
        return view != null && view.getId() != View.NO_ID
                && view.getId() == resourceId(view.getContext(), "settings_preference_fragment_container");
    }

    private static boolean insideLeanbackHost(View view) {
        android.view.ViewParent parent = view.getParent();
        while (parent instanceof View) {
            if (isLeanbackPaneHost((View) parent)) return true;
            parent = parent.getParent();
        }
        return false;
    }

    /** The shipping 8054 uses the 360dp single-pane Leanback host, not the TV two-pane strip.
     * Put the surface and transition clipping on that host, outside its animated fragments. */
    static void prepareLeanbackPaneHost(ViewGroup host, Palette palette) {
        int inset = dp(host.getContext(), PANEL_INSET_DP);
        ViewGroup.LayoutParams params = host.getLayoutParams();
        if (params instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) params;
            if (margins.topMargin != inset || margins.bottomMargin != inset
                    || margins.getMarginStart() != inset || margins.getMarginEnd() != inset) {
                margins.topMargin = inset;
                margins.bottomMargin = inset;
                margins.setMarginStart(inset);
                margins.setMarginEnd(inset);
                host.setLayoutParams(margins);
            }
        }
        if (host.getTag(PANEL_TAG) != null) return;
        host.setBackground(new RoundedSurface(PANEL_BACKGROUND_ARGB, dp(host.getContext(), PANEL_RADIUS_DP)));
        host.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        host.setClipToOutline(true);
        host.setClipChildren(true);
        host.setClipToPadding(true);
        // The rounded BACKGROUND outline casts the platform dialog shadow, not a square bounds shadow.
        host.setStateListAnimator(null);
        host.setElevation(panelElevation(host.getContext()));
        host.setTranslationZ(0);
        host.setTag(PANEL_TAG, Boolean.TRUE);
    }

    static void panel(View view, Palette palette) {
        Context context = view.getContext();
        boolean hosted = insideLeanbackHost(view);
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams margin = (ViewGroup.MarginLayoutParams) params;
            int top = hosted ? 0 : dp(context, PANEL_INSET_DP);
            boolean changed = margin.topMargin != top || margin.bottomMargin != top;
            margin.topMargin = top;
            margin.bottomMargin = top;
            if (hosted && params instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams frame = (FrameLayout.LayoutParams) params;
                changed |= frame.width != ViewGroup.LayoutParams.MATCH_PARENT
                        || frame.getMarginStart() != 0 || frame.getMarginEnd() != 0;
                frame.width = ViewGroup.LayoutParams.MATCH_PARENT;
                frame.setMarginStart(0);
                frame.setMarginEnd(0);
            } else if (!isPaneHost((View) view.getParent()) && params instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams frame = (FrameLayout.LayoutParams) params;
                View parent = (View) view.getParent();
                int parentWidth = parent == null ? 0 : parent.getWidth();
                if (parent instanceof ViewGroup)
                    parentWidth -= parent.getPaddingLeft() + parent.getPaddingRight();
                int maximum = Math.max(0, (parentWidth > 0 ? parentWidth
                        : context.getResources().getDisplayMetrics().widthPixels)
                        - dp(context, PANEL_INSET_DP * 2));
                int width = Math.min(dp(context, 380), maximum);
                changed |= frame.width != width || frame.gravity != Gravity.END
                        || frame.getMarginStart() != dp(context, PANEL_INSET_DP)
                        || frame.getMarginEnd() != dp(context, PANEL_INSET_DP);
                frame.width = width;
                frame.gravity = Gravity.END;
                frame.setMarginStart(dp(context, PANEL_INSET_DP));
                frame.setMarginEnd(dp(context, PANEL_INSET_DP));
            }
            if (changed) view.setLayoutParams(params);
        }
        if (view.getTag(PANEL_TAG) != null) return;
        // The fixed outer host alone owns the surface/shadow. Two fragment roots
        // coexist during a push/pop; giving both an opaque surface darkens their edges.
        view.setBackground(new RoundedSurface(hosted ? Color.TRANSPARENT : PANEL_BACKGROUND_ARGB, dp(context, PANEL_RADIUS_DP)));
        view.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        view.setClipToOutline(true);
        view.setElevation(hosted ? 0 : panelElevation(context));
        if (view instanceof ViewGroup) ((ViewGroup) view).setClipChildren(true);
        view.setTag(PANEL_TAG, Boolean.TRUE);
        int header = resourceId(context, "decor_title_container");
        View titleFrame = header == 0 ? null : view.findViewById(header);
        if (titleFrame != null) {
            titleFrame.setBackgroundColor(Color.TRANSPARENT);
            titleFrame.setElevation(0);
            titleFrame.setMinimumHeight(0);
            titleFrame.setPaddingRelative(dp(context, 20), dp(context, 14), dp(context, 20), dp(context, 8));
        }
        int titleId = resourceId(context, "decor_title");
        View title = titleId == 0 ? null : view.findViewById(titleId);
        if (title instanceof TextView) {
            TextView label = (TextView) title;
            label.setTypeface(MEDIUM, Typeface.NORMAL);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            label.setTextColor(palette.text);
            label.setPadding(0, 0, 0, 0);
            label.setMinHeight(0);
            label.setMinimumHeight(0);
            label.setIncludeFontPadding(false);
            label.setGravity(Gravity.CENTER);
            label.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            ViewGroup.LayoutParams titleParams = label.getLayoutParams();
            if (titleParams instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) titleParams;
                margins.setMargins(0, 0, 0, 0);
                margins.setMarginStart(0);
                margins.setMarginEnd(0);
                margins.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                margins.width = ViewGroup.LayoutParams.MATCH_PARENT;
                label.setLayoutParams(margins);
            }
            label.setSingleLine(false);
            label.setMaxLines(3);
            label.setEllipsize(null);
            label.setHorizontallyScrolling(false);
            label.scrollTo(0, 0);
        }
    }

    static void list(RecyclerView list, Palette palette) {
        if (list.getTag(LIST_TAG) == null) {
            ListStyle style = new ListStyle(list, palette);
            list.setTag(LIST_TAG, style);
            list.setBackgroundColor(Color.TRANSPARENT);
            list.setPaddingRelative(dp(list.getContext(), 12), dp(list.getContext(), 4),
                    dp(list.getContext(), 12), dp(list.getContext(), 12));
            list.setClipToPadding(false);
            list.addOnAttachStateChangeListener(style);
            if (list.isAttachedToWindow()) style.onViewAttachedToWindow(list);
            list.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
                @Override public void onChildViewAttachedToWindow(View view) { row(list, view, palette); }
                @Override public void onChildViewDetachedFromWindow(View view) {}
            });
        }
        for (int i = 0; i < list.getChildCount(); i++) row(list, list.getChildAt(i), palette);
    }

    /** PreferenceViewHolder.resetState restores OEM colors at every bind, even without a layout. */
    private static final class ListStyle implements ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
        final RecyclerView list;
        final Palette palette;
        ViewTreeObserver observed;
        ListStyle(RecyclerView list, Palette palette) { this.list = list; this.palette = palette; }
        @Override public boolean onPreDraw() {
            for (int i = 0; i < list.getChildCount(); i++) row(list, list.getChildAt(i), palette);
            return true;
        }
        @Override public void onViewAttachedToWindow(View view) {
            if (observed != null && observed.isAlive()) observed.removeOnPreDrawListener(this);
            observed = list.getViewTreeObserver();
            observed.addOnPreDrawListener(this);
        }
        @Override public void onViewDetachedFromWindow(View view) {
            if (observed != null && observed.isAlive()) observed.removeOnPreDrawListener(this);
            observed = null;
        }
    }

    private static boolean category(RecyclerView list, View row) {
        int position = list.getChildAdapterPosition(row);
        if (position >= 0 && list.getAdapter() instanceof PreferenceGroupAdapter) {
            return ((PreferenceGroupAdapter) list.getAdapter()).getItem(position) instanceof PreferenceCategory;
        }
        return false;
    }

    private static boolean stockNetworkGlyph(RecyclerView list, View row) {
        int position = list.getChildAdapterPosition(row);
        if (position < 0 || !(list.getAdapter() instanceof PreferenceGroupAdapter)) return false;
        androidx.preference.Preference item = ((PreferenceGroupAdapter) list.getAdapter()).getItem(position);
        return item != null && "projectorsoft_root_NETWORK".equals(item.getKey());
    }

    private static Drawable switchShape(Context context, ColorStateList colors, int width, int height) {
        StateListDrawable result = new StateListDrawable();
        for (int[] state : new int[][]{DISABLED, CHECKED, NORMAL}) {
            GradientDrawable drawable = shape(colors.getColorForState(state, colors.getDefaultColor()), dp(context, height / 2));
            drawable.setSize(dp(context, width), dp(context, height));
            result.addState(state, drawable);
        }
        return result;
    }

    private static final class RowStyle {
        final boolean category, empty;
        final Drawable background;
        RowStyle(boolean category, boolean empty, Drawable background) {
            this.category = category; this.empty = empty; this.background = background;
        }
    }

    private static boolean labelMatches(View row, Palette palette, boolean category) {
        TextView title = row.findViewById(android.R.id.title);
        return title == null || (title.getTextColors().getDefaultColor() == (category ? palette.accent : palette.text)
                && MEDIUM.equals(title.getTypeface()));
    }

    static void row(RecyclerView list, View row, Palette palette) {
        normalizeTextBlock(row);
        boolean category = category(list, row);
        int position = list.getChildAdapterPosition(row);
        boolean empty = category && TextUtils.isEmpty(((PreferenceGroupAdapter) list.getAdapter()).getItem(position).getTitle());
        Object previous = row.getTag(ROW_TAG);
        if (previous instanceof RowStyle && ((RowStyle) previous).category == category
                && ((RowStyle) previous).empty == empty
                && ((RowStyle) previous).background == row.getBackground() && labelMatches(row, palette, category)) return;
        Context context = row.getContext();
        Drawable background = category ? null : palette.row(context);
        row.setTag(ROW_TAG, new RowStyle(category, empty, background));
        row.setBackground(background);
        row.setPaddingRelative(dp(context, empty ? 0 : 14), dp(context, empty ? 0 : category ? 10 : 6),
                dp(context, empty ? 0 : 14), dp(context, empty ? 0 : 6));
        row.setMinimumHeight(dp(context, empty ? 0 : category ? 32 : 44));
        if (row instanceof LinearLayout) ((LinearLayout) row).setGravity(Gravity.CENTER_VERTICAL);
        styleRowContents(row, palette, category, stockNetworkGlyph(list, row));
        TextView title = row.findViewById(android.R.id.title);
        View summary = row.findViewById(android.R.id.summary);
        if (title != null && title.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) title.getLayoutParams();
            int gap = summary != null && summary.getVisibility() == View.VISIBLE ? dp(context, 2) : 0;
            if (margins.bottomMargin != gap) {
                margins.bottomMargin = gap;
                title.setLayoutParams(margins);
            }
        }
    }

    /** OEM Wi-Fi adds 16dp above AND below its text, inside our row padding.
     * Normalize the standard title/summary block for all preference rows so network
     * and Bluetooth rows use the same spacing. Keep wrapping and natural height. */
    private static void normalizeTextBlock(View row) {
        TextView title = row.findViewById(android.R.id.title);
        View summary = row.findViewById(android.R.id.summary);
        if (title == null || !(title.getParent() instanceof ViewGroup)) return;
        ViewGroup block = (ViewGroup) title.getParent();
        if (block == row || summary == null || summary.getParent() != block) return;
        if (block.getPaddingTop() != 0 || block.getPaddingBottom() != 0)
            block.setPaddingRelative(block.getPaddingStart(), 0, block.getPaddingEnd(), 0);
        if (block.getMinimumHeight() != 0) block.setMinimumHeight(0);
        ViewGroup.LayoutParams params = block.getLayoutParams();
        if (params != null && params.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT;block.setLayoutParams(params);
        }
        if (title.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams margins=(ViewGroup.MarginLayoutParams)title.getLayoutParams();
            int gap=summary.getVisibility()==View.VISIBLE?dp(row.getContext(),2):0;
            if(margins.bottomMargin!=gap){margins.bottomMargin=gap;title.setLayoutParams(margins);}
        }
    }

    private static void styleRowContents(View view, Palette palette, boolean category, boolean networkGlyph) {
        if (view instanceof Space) {
            ViewGroup.LayoutParams space = view.getLayoutParams();
            if (space != null && space.height > 0) { space.height = 0; view.setLayoutParams(space); }
        } else if (view instanceof Switch) {
            Switch toggle = (Switch) view;
            toggle.setSwitchMinWidth(dp(view.getContext(), 42));
            toggle.setThumbDrawable(switchShape(view.getContext(), palette.controls, 20, 20));
            toggle.setTrackDrawable(switchShape(view.getContext(), palette.tracks, 42, 24));
            toggle.setThumbTintList(palette.controls);
            toggle.setTrackTintList(palette.tracks);
        } else if (view instanceof SwitchCompat) {
            SwitchCompat toggle = (SwitchCompat) view;
            toggle.setSwitchMinWidth(dp(view.getContext(), 42));
            toggle.setThumbDrawable(switchShape(view.getContext(), palette.controls, 20, 20));
            toggle.setTrackDrawable(switchShape(view.getContext(), palette.tracks, 42, 24));
            toggle.setThumbTintList(palette.controls);
            toggle.setTrackTintList(palette.tracks);
        } else if (view instanceof CompoundButton) {
            ((CompoundButton) view).setButtonTintList(palette.controls);
        } else if (view instanceof ProgressBar) {
            ((ProgressBar) view).setProgressTintList(ColorStateList.valueOf(palette.accent));
            ((ProgressBar) view).setProgressBackgroundTintList(ColorStateList.valueOf(palette.card));
            if (view instanceof SeekBar) ((SeekBar) view).setThumbTintList(ColorStateList.valueOf(palette.accent));
        } else if (view instanceof TextView && !(view instanceof EditText)) {
            TextView label = (TextView) view;
            boolean summary = view.getId() == android.R.id.summary;
            label.setIncludeFontPadding(false);
            label.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            label.setTypeface(summary ? REGULAR : MEDIUM, Typeface.NORMAL);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, category ? 14 : summary ? 14 : 18);
            label.setSingleLine(false);
            label.setMaxLines(summary ? 5 : 3);
            label.setTextColor(category ? ColorStateList.valueOf(palette.accent)
                    : summary ? palette.secondaryText : palette.primaryText);
            if (!category && label.getTag(ROW_TAG) == null && !(label instanceof CheckedTextView))
                label.setDuplicateParentStateEnabled(true);
            if (label instanceof CheckedTextView) ((CheckedTextView) label).setCheckMarkTintList(palette.controls);
        } else if (view instanceof ImageView) {
            ImageView icon = (ImageView) view;
            Drawable image = icon.getDrawable();
            // Stock Wi-Fi is a selector/wrapper on 8054, not necessarily a VectorDrawable.
            // Scope its tint to this known monochrome root glyph; retain full-color app/device artwork.
            if ((networkGlyph && view.getId() == android.R.id.icon) || image instanceof VectorDrawable
                    || icon.getImageTintList() != null || (image != null
                    && image.getClass().getName().contains("StockMainSettingsMenu$MenuIcon"))) {
                icon.setImageTintList(palette.primaryText);
                icon.setDuplicateParentStateEnabled(true);
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            // Only structural descendants inherit the row focus. Checkable widgets retain their OWN states.
            if (!category && view.getTag(ROW_TAG) == null) group.setDuplicateParentStateEnabled(true);
            for (int i = 0; i < group.getChildCount(); i++)
                styleRowContents(group.getChildAt(i), palette, category, networkGlyph);
        }
    }

    static void scan(View view, Palette palette) {
        View parent = view.getParent() instanceof View ? (View) view.getParent() : null;
        if (isLeanbackPaneHost(parent)) prepareLeanbackPaneHost((ViewGroup) parent, palette);
        scan(view, palette, resourceId(view.getContext(), "main_frame"));
    }

    private static void scan(View view, Palette palette, int frameId) {
        if (view instanceof RecyclerView) {
            list((RecyclerView) view, palette);
            return;
        }
        if (frameId != 0 && view.getId() == frameId) panel(view, palette);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            if (isPaneHost(group)) preparePaneHost(group);
            if (isLeanbackPaneHost(group)) prepareLeanbackPaneHost(group, palette);
            for (int i = 0; i < group.getChildCount(); i++) scan(group.getChildAt(i), palette, frameId);
        }
    }

    static void styleDialog(Dialog dialog) {
        try { styleDialogContents(dialog); }
        catch (RuntimeException | LinkageError error) {
            android.util.Log.w("TvSettingsPlusMOD", "Dialog presentation unavailable; keeping its actions", error);
        }
    }

    private static void styleDialogContents(Dialog dialog) {
        if (dialog == null || dialog.getWindow() == null) return;
        Window window = dialog.getWindow();
        Palette palette = palette(dialog.getContext());
        window.setBackgroundDrawable(palette.panel(dialog.getContext()));
        View content = window.findViewById(android.R.id.content);
        if (content != null) {
            content.setClipToOutline(true);
            // Retain the rounded clipping outline without drawing a second fill.
            content.setBackground(new RoundedSurface(Color.TRANSPARENT,
                    dp(dialog.getContext(), PANEL_RADIUS_DP)));
            dialogContents(content, palette);
        }
        // Platform and AppCompat alerts use alertTitle rather than the Leanback decor_title.
        int titleId = resourceId(dialog.getContext(), "alertTitle");
        View title = titleId == 0 ? null : window.getDecorView().findViewById(titleId);
        if (title == null) {
            titleId = dialog.getContext().getResources().getIdentifier("alertTitle", "id", "android");
            title = titleId == 0 ? null : window.getDecorView().findViewById(titleId);
        }
        if (title instanceof TextView) {
            TextView label = (TextView) title;
            label.setGravity(Gravity.CENTER);
            label.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            label.setTypeface(MEDIUM, Typeface.NORMAL);
            label.setSingleLine(false);
            label.setMaxLines(3);
            ViewGroup.LayoutParams params = label.getLayoutParams();
            params.width = ViewGroup.LayoutParams.MATCH_PARENT;
            label.setLayoutParams(params);
        }
    }

    private static void dialogContents(View view, Palette palette) {
        if (view.getTag(TEXT_TAG) == null) {
            view.setTag(TEXT_TAG, Boolean.TRUE);
            if (view instanceof TextView) {
                TextView label = (TextView) view;
                label.setTypeface(view.getId() == android.R.id.title ? MEDIUM : REGULAR, Typeface.NORMAL);
                label.setTextColor(view instanceof Button ? palette.accent : palette.text);
                if (view instanceof EditText) {
                    label.setHintTextColor(palette.secondary);
                    view.setBackgroundTintList(palette.controls);
                }
                if (view instanceof CompoundButton) ((CompoundButton) view).setButtonTintList(palette.controls);
            }
            if ((view instanceof android.widget.LinearLayout || view instanceof FrameLayout
                    || view instanceof android.widget.RelativeLayout)
                    && view.getId() != android.R.id.content) {
                view.setBackgroundColor(Color.TRANSPARENT);
            }
            if (view instanceof ProgressBar) {
                ((ProgressBar) view).setProgressTintList(ColorStateList.valueOf(palette.accent));
                ((ProgressBar) view).setProgressBackgroundTintList(ColorStateList.valueOf(palette.card));
                if (view instanceof SeekBar) ((SeekBar) view).setThumbTintList(ColorStateList.valueOf(palette.accent));
            }
        }
        if (view instanceof RecyclerView) list((RecyclerView) view, palette);
        else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) dialogContents(group.getChildAt(i), palette);
        }
    }
}

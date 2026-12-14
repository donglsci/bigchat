package com.example.bigchat;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 大字聊天：界面仿聊天窗口（顶部标题栏 + 消息区 + 底部输入栏），
 * 点输入框调用系统输入法；发送后所有文字自动二分查找最佳字号，
 * 使全部内容恰好铺满消息区（无滚动条），方便视障群体阅读。
 */
public class MainActivity extends Activity {

    private static final int COLOR_BG = Color.parseColor("#EDEDED");
    private static final int COLOR_BAR = Color.parseColor("#F7F7F7");
    private static final int COLOR_DIVIDER = Color.parseColor("#DCDCDC");
    private static final int COLOR_BUBBLE = Color.parseColor("#95EC69");
    private static final int COLOR_TEXT = Color.parseColor("#1A1A1A");
    private static final int COLOR_SEND = Color.parseColor("#07C160");
    private static final int COLOR_DELETE = Color.parseColor("#E64340");
    private static final int COLOR_EDIT = Color.parseColor("#1E88E5");

    /** 自动缩放的字号搜索范围（sp） */
    private static final float MIN_SIZE_SP = 12f;
    private static final float MAX_SIZE_SP = 300f;

    // 设计常量（dp）
    private static final float PAD_BUBBLE_H = 14f;
    private static final float PAD_BUBBLE_V = 12f;
    private static final float GAP = 12f;

    private float density = 2f;

    private LinearLayout messageArea;
    private LinearLayout messageColumn;
    private TextView placeholder;
    private EditText input;

    private TextView probe;

    private Button sendBtn;
    private FrameLayout editingRow;

    private float lastW = -1f;
    private float lastH = -1f;

    private float dp(float v) {
        return v * density;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        root.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT));

        root.addView(buildTitleBar());
        root.addView(divider());
        root.addView(buildMessageArea());
        root.addView(buildInputBar());

        setContentView(root);

        // 窗口尺寸变化（键盘弹出/收起、旋转屏幕）时自动重算字号
        getWindow().getDecorView().getViewTreeObserver()
                .addOnGlobalLayoutListener(() -> {
                    float w = messageArea.getWidth();
                    float h = messageArea.getHeight();
                    if (w > 0 && h > 0 && (w != lastW || h != lastH)) {
                        lastW = w;
                        lastH = h;
                        refit();
                    }
                });
    }

    /** 顶部标题栏，仿聊天窗口 */
    private View buildTitleBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) dp(50)));

        View left = new View(this);
        bar.addView(left, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView title = new TextView(this);
        title.setText("大字聊天");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTextColor(Color.parseColor("#111111"));
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        bar.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        View right = new View(this);
        bar.addView(right, new LinearLayout.LayoutParams(0, 1, 1f));
        return bar;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(COLOR_DIVIDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) Math.max(1, density * 0.5)));
        return v;
    }

    /** 消息区：普通 LinearLayout，不用 ScrollView —— 天然没有滚动条 */
    private View buildMessageArea() {
        messageArea = new LinearLayout(this);
        messageArea.setOrientation(LinearLayout.VERTICAL);
        messageArea.setGravity(Gravity.CENTER);
        messageArea.setPadding(0, (int) dp(8), 0, (int) dp(8));
        messageArea.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        placeholder = new TextView(this);
        placeholder.setText("在下方输入文字\n发送后自动放大、铺满屏幕");
        placeholder.setGravity(Gravity.CENTER);
        placeholder.setTextColor(Color.parseColor("#9A9A9A"));
        placeholder.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        messageArea.addView(placeholder, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        messageColumn = new LinearLayout(this);
        messageColumn.setOrientation(LinearLayout.VERTICAL);
        messageColumn.setVisibility(View.GONE);
        messageArea.addView(messageColumn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        // 探针 TextView：与气泡同参数，挂进视图树（GONE 不参与布局）
        // 供 refit 真实 measure 用；独立未挂载的 TextView 在部分系统上 setText 会 NPE
        probe = new TextView(this);
        probe.setPadding((int) dp(PAD_BUBBLE_H), (int) dp(PAD_BUBBLE_V),
                (int) dp(PAD_BUBBLE_H), (int) dp(PAD_BUBBLE_V));
        probe.setIncludeFontPadding(true);
        probe.setVisibility(View.GONE);
        messageArea.addView(probe, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return messageArea;
    }

    /** 底部输入栏：白色圆角输入框（点击调用系统输入法）+ 发送按钮 */
    private View buildInputBar() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(divider());

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(COLOR_BAR);
        int p = (int) dp(8);
        bar.setPadding(p, p, p, p);

        input = new EditText(this);
        input.setHint("输入文字，点「发送」");
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        input.setTextColor(COLOR_TEXT);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        GradientDrawable ibg = new GradientDrawable();
        ibg.setColor(Color.WHITE);
        ibg.setCornerRadius(dp(22));
        input.setBackground(ibg);
        input.setPadding((int) dp(16), (int) dp(10), (int) dp(16), (int) dp(10));
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND
                    || actionId == EditorInfo.IME_ACTION_DONE) {
                sendMessage();
                return true;
            }
            return false;
        });
        bar.addView(input, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        sendBtn = new Button(this);
        sendBtn.setText("发送");
        sendBtn.setTextColor(Color.WHITE);
        sendBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        sendBtn.setTypeface(sendBtn.getTypeface(), Typeface.BOLD);
        GradientDrawable sbg = new GradientDrawable();
        sbg.setColor(COLOR_SEND);
        sbg.setCornerRadius(dp(20));
        sendBtn.setBackground(sbg);
        sendBtn.setPadding((int) dp(18), (int) dp(10), (int) dp(18), (int) dp(10));
        sendBtn.setOnClickListener(v -> sendMessage());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = (int) dp(8);
        bar.addView(sendBtn, slp);

        wrap.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private void sendMessage() {
        String t = input.getText().toString().trim();
        if (editingRow != null) {
            // 编辑态：把输入栏内容存回原气泡并重算字号
            if (t.length() == 0) {
                return;
            }
            ((TextView) editingRow.getChildAt(0)).setText(t);
            cancelEdit();
            input.setText("");
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
            refit();
            return;
        }
        if (t.length() == 0) {
            return;
        }
        addMessage(t);
        input.setText("");
        // 收起输入法，让文字铺满整个窗口方便阅读
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        refit();
    }

    /** 新增一条绿色气泡消息（微信绿）；长按气泡弹出「编辑 / 删除」菜单 */
    private void addMessage(String text) {
        placeholder.setVisibility(View.GONE);
        messageColumn.setVisibility(View.VISIBLE);

        FrameLayout row = new FrameLayout(this);

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_TEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        tv.setPadding((int) dp(PAD_BUBBLE_H), (int) dp(PAD_BUBBLE_V),
                (int) dp(PAD_BUBBLE_H), (int) dp(PAD_BUBBLE_V));
        tv.setBackground(bubbleBg());
        tv.setOnLongClickListener(v -> {
            toggleMenu(row);
            return true;
        });
        tv.setOnClickListener(v -> {
            if (editingRow == row) {
                cancelEdit();
            }
            hideAllMenus();
        });
        row.addView(tv, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));

        // 长按菜单：编辑 + 删除 两个按钮并排
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setVisibility(View.GONE);

        Button edit = new Button(this);
        edit.setText("编辑");
        edit.setTextColor(Color.WHITE);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        edit.setTypeface(edit.getTypeface(), Typeface.BOLD);
        GradientDrawable ebg = new GradientDrawable();
        ebg.setColor(COLOR_EDIT);
        ebg.setCornerRadius(dp(14));
        edit.setBackground(ebg);
        edit.setPadding((int) dp(14), (int) dp(6), (int) dp(14), (int) dp(6));
        edit.setOnClickListener(v -> startEdit(row));
        actions.addView(edit, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        Button del = new Button(this);
        del.setText("删除");
        del.setTextColor(Color.WHITE);
        del.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        del.setTypeface(del.getTypeface(), Typeface.BOLD);
        GradientDrawable dbg = new GradientDrawable();
        dbg.setColor(COLOR_DELETE);
        dbg.setCornerRadius(dp(14));
        del.setBackground(dbg);
        del.setPadding((int) dp(14), (int) dp(6), (int) dp(14), (int) dp(6));
        del.setOnClickListener(v -> {
            if (editingRow == row) {
                cancelEdit();
            }
            hideAllMenus();
            messageColumn.removeView(row);
            if (messageColumn.getChildCount() == 0) {
                messageColumn.setVisibility(View.GONE);
                placeholder.setVisibility(View.VISIBLE);
            }
            refit();
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = (int) dp(8);
        actions.addView(del, dlp);

        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.END | Gravity.BOTTOM);
        alp.rightMargin = (int) dp(10);
        alp.bottomMargin = (int) dp(8);
        row.addView(actions, alp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        if (messageColumn.getChildCount() > 0) {
            lp.topMargin = (int) dp(GAP);
        }
        messageColumn.addView(row, lp);
    }

    /** 切换某条消息的长按菜单显示（同时隐藏其它菜单） */
    private void toggleMenu(FrameLayout row) {
        View actions = row.getChildAt(1);
        boolean show = actions.getVisibility() != View.VISIBLE;
        hideAllMenus();
        if (show) {
            actions.setVisibility(View.VISIBLE);
        }
    }

    private void hideAllMenus() {
        for (int i = 0; i < messageColumn.getChildCount(); i++) {
            FrameLayout row = (FrameLayout) messageColumn.getChildAt(i);
            row.getChildAt(1).setVisibility(View.GONE);
        }
    }

    /** 气泡背景（微信绿）；编辑中的气泡加蓝色描边 */
    private GradientDrawable bubbleBg() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_BUBBLE);
        bg.setCornerRadius(dp(10));
        return bg;
    }

    /** 把指定行的文字回填到输入栏进入编辑态：发送键变蓝色「保存」，气泡加蓝框 */
    private void startEdit(FrameLayout row) {
        if (editingRow != null && editingRow != row) {
            markEditing(editingRow, false);
        }
        editingRow = row;
        markEditing(row, true);
        TextView tv = (TextView) row.getChildAt(0);
        input.setText(tv.getText());
        input.setSelection(input.getText().length());
        setSendMode(true);
        hideAllMenus();
        input.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
    }

    /** 结束编辑态（保存后、或删除被编辑的消息时）；不改动输入栏内容 */
    private void cancelEdit() {
        if (editingRow == null) {
            return;
        }
        markEditing(editingRow, false);
        editingRow = null;
        setSendMode(false);
    }

    /** 发送键两种状态：发送（绿）/ 保存（蓝） */
    private void setSendMode(boolean editing) {
        sendBtn.setText(editing ? "保存" : "发送");
        GradientDrawable sbg = new GradientDrawable();
        sbg.setColor(editing ? COLOR_EDIT : COLOR_SEND);
        sbg.setCornerRadius(dp(20));
        sendBtn.setBackground(sbg);
    }

    private void markEditing(FrameLayout row, boolean on) {
        GradientDrawable bg = bubbleBg();
        if (on) {
            bg.setStroke((int) dp(2), COLOR_EDIT);
        }
        ((TextView) row.getChildAt(0)).setBackground(bg);
    }

    /**
     * 二分查找最大字号：使所有气泡（含内边距、间距）总高度
     * 恰好不超过消息区可用高度 —— 即“尽可能充满整个聊天窗口”。
     */
    private void refit() {
        final int n = messageColumn.getChildCount();
        if (n == 0) {
            return;
        }
        int availW = messageArea.getWidth()
                - messageArea.getPaddingLeft() - messageArea.getPaddingRight();
        int availH = messageArea.getHeight()
                - messageArea.getPaddingTop() - messageArea.getPaddingBottom();
        if (availW <= 0 || availH <= 0) {
            return;
        }
        int gap = (int) dp(GAP);

        float lo = MIN_SIZE_SP * density;
        float hi = MAX_SIZE_SP * density;
        for (int i = 0; i < 42; i++) {
            float mid = (lo + hi) / 2f;
            if (totalHeight(mid, availW, n, gap) <= availH - 1) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        for (int i = 0; i < n; i++) {
            TextView tv = (TextView) ((FrameLayout) messageColumn.getChildAt(i)).getChildAt(0);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, lo);
        }
    }

    /**
     * 用与气泡参数完全一致的探针 TextView 走真实 measure 路径计算总高度，
     * 比 StaticLayout 估算更精确（含字体内边距），避免末行被裁切。
     */
    private float totalHeight(float sizePx, int availW, int n, int gap) {
        if (probe == null) {
            return 0f;
        }
        probe.setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx);
        float total = 0f;
        for (int i = 0; i < n; i++) {
            TextView tv = (TextView) ((FrameLayout) messageColumn.getChildAt(i)).getChildAt(0);
            probe.setText(tv.getText());
            probe.measure(
                    View.MeasureSpec.makeMeasureSpec(availW, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            total += probe.getMeasuredHeight();
        }
        total += gap * (n - 1);
        return total;
    }
}
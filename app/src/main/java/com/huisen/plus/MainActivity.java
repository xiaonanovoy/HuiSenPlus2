package com.huisen.plus;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextColor(color); t.setTextSize(size);
        t.setPadding(0, dp(8), 0, dp(8));
        return t;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(28), dp(22), dp(22));
        root.setBackgroundColor(Color.rgb(19, 17, 27));
        TextView title = text("HuiSen Plus · 回森助手", 23, Color.WHITE);
        title.setGravity(Gravity.CENTER_VERTICAL); root.addView(title);
        root.addView(text("版本 1.1.0 · 可视化诊断版", 14, Color.rgb(190, 170, 225)));
        root.addView(text("【测试一：弹窗检测】", 18, Color.rgb(180, 220, 255)));
        root.addView(text("启用 LSPosed 模块并重开回森后，应先看到“回森助手已注入”。开始一段短 K 歌录音后，如果录音回调成功，会再弹出“检测成功：已收到回森录音音频数据”。", 15, Color.WHITE));
        root.addView(text("【测试二：麦克风增益对比】", 18, Color.rgb(180, 220, 255)));
        root.addView(text("当前版本会探测录音启动、音频回调及增益/音量读取接口，但不会擅自修改声音。真正可听的 A/B 增益对比需要先确认回森实际调用的增益设置接口和参数范围；确认前不会放入无效滑块或冒险放大音频。", 15, Color.WHITE));
        root.addView(text("怎么测试", 18, Color.rgb(180, 220, 255)));
        root.addView(text("1. 在 LSPosed 启用本模块，作用域只选回森。\n2. 强制停止并重新打开回森。\n3. 进入 K 歌录音，录制约 5 秒。\n4. 留意是否出现两条弹窗提示。", 15, Color.WHITE));
        root.addView(text("弹窗每类事件只出现一次，避免录音时反复打扰。", 13, Color.LTGRAY));
        setContentView(root);
    }
}

package com.xr.flash;

import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.memorytest.monitor.R;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Flash 专项测试主页：用例清单 + 执行 + 结果 + HTML 报告导出。 */
public class FlashTestActivity extends AppCompatActivity {

    private final List<FlashCases.Case> cases = FlashCases.ALL;
    private final List<CheckBox> checks = new ArrayList<>();
    private final List<EditText> roundInputs = new ArrayList<>();
    private final Map<String, FlashReport.Row> results = new LinkedHashMap<>();

    private LinearLayout caseList;
    private TextView tvLog;
    private TextView tvSummary;
    private ScrollView logScroll;
    private Button btnRun, btnStop, btnExport;

    private volatile boolean running;
    private FlashTestEngine engine;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_flash_test);

        caseList = findViewById(R.id.caseList);
        tvLog = findViewById(R.id.tvLog);
        tvSummary = findViewById(R.id.tvSummary);
        logScroll = findViewById(R.id.logScroll);
        btnRun = findViewById(R.id.btnRun);
        btnStop = findViewById(R.id.btnStop);
        btnExport = findViewById(R.id.btnExport);

        buildCaseList();
        updateSummary();

        findViewById(R.id.btnSelectAll).setOnClickListener(v -> setAll(true));
        findViewById(R.id.btnSelectNone).setOnClickListener(v -> setAll(false));
        findViewById(R.id.btnSelectAuto).setOnClickListener(v -> {
            for (int i = 0; i < cases.size(); i++) checks.get(i).setChecked(cases.get(i).auto);
            updateSummary();
        });

        btnRun.setOnClickListener(v -> startRun());
        btnStop.setOnClickListener(v -> {
            if (engine != null) engine.stop();
            // 中止掉电测试：清除持久化状态，避免开机后继续
            if (FlashState.getBoolean(this, FlashState.K_ACTIVE, false)) {
                FlashState.setAll(this,
                        FlashState.K_ACTIVE, false,
                        FlashState.K_PHASE, "idle");
                log("已中止掉电测试状态");
            }
            log("请求停止…");
        });
        btnExport.setOnClickListener(v -> export());

        resumePowerCutIfNeeded();
    }

    /** 开机后若掉电测试处于 rebooting 阶段，自动校验上一轮并续跑。 */
    private void resumePowerCutIfNeeded() {
        boolean active = FlashState.getBoolean(this, FlashState.K_ACTIVE, false);
        String phase = FlashState.getString(this, FlashState.K_PHASE, "");
        if (!active || !"rebooting".equals(phase)) return;
        log("检测到掉电测试重启恢复，正在校验并续跑…");
        new Thread(() -> {
            PowerCutHelper.onBootResume(this);
            runOnUiThread(() -> {
                FlashReport.Row row = PowerCutHelper.buildResultRow(this);
                if (row != null) {
                    results.put(row.testCase.id, row);
                    updateSummary();
                }
                if (!FlashState.getBoolean(this, FlashState.K_ACTIVE, false)) {
                    Toast.makeText(this, "掉电测试已完成", Toast.LENGTH_LONG).show();
                }
            });
        }, "flash-resume").start();
    }

    private void buildCaseList() {
        caseList.removeAllViews();
        checks.clear();
        roundInputs.clear();
        for (FlashCases.Case c : cases) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(6, 8, 6, 8);
            row.setBackgroundResource(R.drawable.flash_case_row);

            CheckBox cb = new CheckBox(this);
            cb.setChecked(false);
            cb.setOnCheckedChangeListener((CompoundButton b, boolean checked) -> updateSummary());
            checks.add(cb);
            row.addView(cb, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            TextView tv = new TextView(this);
            String tag = c.auto ? "[自动]" : "[手工]";
            tv.setText(c.id + "  " + tag + "  " + c.title + "\n    " + c.category + " · " + c.type);
            tv.setTextColor(c.auto ? 0xffdddddd : 0xff9999aa);
            tv.setTextSize(12);
            tv.setPadding(4, 0, 0, 0);
            tv.setOnClickListener(v -> showDetail(c));
            row.addView(tv, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView lbl = new TextView(this);
            lbl.setText("轮次");
            lbl.setTextColor(0xff888899);
            lbl.setTextSize(10);
            row.addView(lbl, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            EditText et = new EditText(this);
            et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            et.setText(String.valueOf(c.defaultRounds));
            et.setTextSize(12);
            et.setTextColor(0xffffffff);
            et.setSingleLine(true);
            et.setWidth((int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,
                    46, getResources().getDisplayMetrics()));
            roundInputs.add(et);
            row.addView(et, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            caseList.addView(row);
        }
    }

    private void showDetail(FlashCases.Case c) {
        TextView tv = new TextView(this);
        tv.setTextSize(13);
        tv.setTextColor(0xff222222);
        tv.setPadding(16, 12, 16, 12);
        tv.setText("编号：" + c.id + "\n类别：" + c.category + "\n标题：" + c.title
                + "\n类型：" + c.type + (c.auto ? "（可自动执行）" : "（需现场手工执行）")
                + "\n\n测试目的：\n" + c.purpose
                + "\n\n预置条件：\n" + c.precondition
                + "\n\n测试步骤：\n" + c.steps
                + "\n\n预期结果：\n" + c.expected
                + "\n\n执行键：" + c.key);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle(c.title)
                .setView(sv)
                .setPositiveButton("关闭", null)
                .show();
    }

    private void setAll(boolean checked) {
        for (CheckBox cb : checks) cb.setChecked(checked);
        updateSummary();
    }

    private int selectedCount() {
        int n = 0;
        for (CheckBox cb : checks) if (cb.isChecked()) n++;
        return n;
    }

    private void updateSummary() {
        int pass = 0, fail = 0;
        for (FlashReport.Row r : results.values()) {
            if ("PASS".equals(r.result)) pass++;
            else if ("FAIL".equals(r.result)) fail++;
        }
        tvSummary.setText(String.format(Locale.CHINA,
                "已勾选 %d / %d 项 · 已完成 PASS %d / FAIL %d",
                selectedCount(), cases.size(), pass, fail));
    }

    private void log(final String line) {
        runOnUiThread(() -> {
            tvLog.append("\n" + line);
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
        });
    }

    private void startRun() {
        if (running) {
            Toast.makeText(this, "正在执行中", Toast.LENGTH_SHORT).show();
            return;
        }
        final List<Integer> selectedIdx = new ArrayList<>();
        for (int i = 0; i < cases.size(); i++) {
            if (checks.get(i).isChecked()) selectedIdx.add(i);
        }
        if (selectedIdx.isEmpty()) {
            Toast.makeText(this, "请先勾选用例", Toast.LENGTH_SHORT).show();
            return;
        }

        // 掉电测试会触发重启，必须单独运行
        for (int idx : selectedIdx) {
            if ("powercut".equals(cases.get(idx).key)) {
                if (selectedIdx.size() > 1) {
                    Toast.makeText(this, "掉电测试会重启设备，请只勾选该项单独运行",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                startPowerCut(cases.get(idx), parseRound(idx, cases.get(idx).defaultRounds));
                return;
            }
        }

        final FlashTestEngine.Config cfg = new FlashTestEngine.Config();
        cfg.fileCount = parseInt(R.id.etFiles, cfg.fileCount);
        cfg.threads = parseInt(R.id.etThreads, cfg.threads);
        cfg.durationSec = parseInt(R.id.etSeconds, cfg.durationSec);

        File base = new File(getExternalFilesDir(null), "flash_tests");
        if (!base.exists()) base.mkdirs();
        engine = new FlashTestEngine(base, cfg);
        running = true;
        btnRun.setEnabled(false);
        btnStop.setEnabled(true);
        tvLog.setText("开始执行 " + selectedIdx.size() + " 项…");

        final FlashTestEngine eng = engine;
        new Thread(() -> {
            for (int idx : selectedIdx) {
                if (eng.isStoppedFlag()) break;
                final FlashCases.Case c = cases.get(idx);
                int rounds = parseRound(idx, c.defaultRounds);
                if ("dram".equals(c.key)) continue; // 已删除的用例兜底
                cfg.rounds = rounds;
                final int[] lastPct = {0};
                FlashTestEngine.Result r = eng.run(c, new FlashTestEngine.Listener() {
                    @Override
                    public void log(String line) {
                        FlashTestActivity.this.log("[" + c.id + "] " + line);
                    }
                    @Override
                    public void progress(int percent) {
                        if (percent >= lastPct[0] + 20 || percent == 100) {
                            lastPct[0] = percent;
                            FlashTestActivity.this.log("[" + c.id + "] 进度 " + percent + "%");
                        }
                    }
                });
                String status = r.pass ? "PASS" : "FAIL";
                results.put(c.id, new FlashReport.Row(c, status,
                        "轮次 " + rounds + "\n" + r.detail));
                log("[" + c.id + "] " + c.title + " (轮次 " + rounds + ") => "
                        + status + "：" + r.detail);
                runOnUiThread(FlashTestActivity.this::updateSummary);
            }
            running = false;
            runOnUiThread(() -> {
                btnRun.setEnabled(true);
                btnStop.setEnabled(false);
                updateSummary();
                Toast.makeText(FlashTestActivity.this, "执行结束", Toast.LENGTH_SHORT).show();
            });
        }, "flash-runner").start();
    }

    /** 启动掉电重启测试：写入大文件 → 重启 → 开机校验 → 下一轮，状态跨重启持久化。 */
    private void startPowerCut(FlashCases.Case c, int rounds) {
        running = true;
        btnRun.setEnabled(false);
        btnStop.setEnabled(true);
        tvLog.setText("掉电测试启动：" + c.title + "，共 " + rounds + " 轮");
        PowerCutHelper.begin(this, rounds, c);
        Toast.makeText(this, "开始写入大文件，随后将自动重启设备；开机后自动续跑",
                Toast.LENGTH_LONG).show();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            // 若重启失败（无平台签名 / REBOOT 权限），服务会写入 FAIL 状态，此处恢复 UI
            if (FlashState.getBoolean(this, FlashState.K_ACTIVE, false)) return;
            running = false;
            btnRun.setEnabled(true);
            btnStop.setEnabled(false);
            FlashReport.Row row = PowerCutHelper.buildResultRow(this);
            if (row != null) {
                results.put(row.testCase.id, row);
                updateSummary();
            }
        }, 5000);
    }

    private int parseRound(int idx, int fallback) {
        try {
            EditText et = roundInputs.get(idx);
            int v = Integer.parseInt(et.getText().toString().trim());
            return v > 0 ? v : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private int parseInt(int id, int fallback) {
        try {
            String s = ((EditText) findViewById(id)).getText().toString().trim();
            int v = Integer.parseInt(s);
            return v > 0 ? v : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private void export() {
        if (results.isEmpty()) {
            Toast.makeText(this, "还没有测试结果", Toast.LENGTH_SHORT).show();
            return;
        }
        // 掉电测试结果跨重启保存在 SharedPreferences，导出时合并进来
        FlashReport.Row pc = PowerCutHelper.buildResultRow(this);
        if (pc != null) results.put(pc.testCase.id, pc);

        List<FlashReport.Row> rows = new ArrayList<>();
        for (FlashCases.Case c : cases) {
            FlashReport.Row r = results.get(c.id);
            rows.add(r != null ? r : new FlashReport.Row(c, "SKIP", "未执行"));
        }
        try {
            File f = FlashReport.export(this, rows);
            Toast.makeText(this, "报告已导出:\n" + f.getAbsolutePath(), Toast.LENGTH_LONG).show();
            log("报告: " + f.getAbsolutePath());
        } catch (Exception e) {
            Toast.makeText(this, "导出失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onDestroy() {
        if (engine != null) engine.stop();
        super.onDestroy();
    }
}

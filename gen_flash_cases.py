# -*- coding: utf-8 -*-
"""从 XR_flash专项测试报告_V2.1.xlsx 生成 Java 用例目录。

用法: python gen_flash_cases.py
输出: app/src/main/java/com/xr/flash/FlashCases.java
"""
import json
import os

import openpyxl

ROOT = r"e:\11_tool\trae\TestU"
XLSX = os.path.join(ROOT, "XR_flash专项测试报告_V2.1.xlsx")
SHEET = "存储器测试报告"
OUT = os.path.join(ROOT, "app", "src", "main", "java", "com", "xr", "flash", "FlashCases.java")

# 标题 -> (执行键, 是否可自动执行, 默认轮数)
EXEC_MAP = {
    "版本下载测试": ("manual_download", False, 1),
    "DRAMTest": ("dram", True, 20),
    "EMMCTest": ("manual_emmc", False, 1),
    "文件创建删除压力测试": ("file_create_delete", True, 20),
    "文件夹删除压力测试": ("folder_delete", True, 10),
    "随机读写测试": ("random_rw", True, 5),
    "顺序读写测试": ("sequential_rw", True, 10),
    "文件夹跳变测试": ("folder_jump", True, 3),
    "多线程同时写文件测试": ("multi_thread", True, 10),
    "读写混合压力测试": ("mixed_rw", True, 3),
    "寿命测试": ("lifetime", True, 1),
    "睡眠唤醒写入测试（单独测试不插充电器）": ("sleep_wake", True, 5),
    "突然掉电测试（单独测试）": ("powercut", True, 3),
    "新版寿命测试": ("new_lifetime", True, 3),
    "文件系统测试": ("fs_sync", True, 10),
    "文件损坏校验测试": ("manual_udc", False, 1),
    "文件损坏校验测试2": ("md5_check", True, 5),
    "内存填充": ("manual_fill", False, 1),
    "手机模块操作": ("manual_module", False, 1),
    "自动关开机并检测": ("manual_reboot", False, 1),
    "USB文件传输模式压力测试": ("manual_usb", False, 1),
    "SD 对EMMC 的干扰": ("manual_sd", False, 1),
    "wifi/蓝牙/NFC 对EMMC的干扰": ("manual_radio", False, 1),
    "编辑短信测试": ("manual_sms_edit", False, 1),
    "复制短信测试": ("manual_sms_copy", False, 1),
    "图片浏览测试": ("manual_gallery_view", False, 1),
    "图片删除测试": ("manual_gallery_delete", False, 1),
}


def norm(v):
    return "" if v is None else str(v).strip()


def load_cases():
    wb = openpyxl.load_workbook(XLSX, data_only=True)
    ws = wb[SHEET]
    # 合并单元格首值缓存：A11:A27 / B11:B24 / D11:D24 等
    merged = {}
    for rng in ws.merged_cells.ranges:
        val = ws.cell(rng.min_row, rng.min_col).value
        for r in range(rng.min_row, rng.max_row + 1):
            for c in range(rng.min_col, rng.max_col + 1):
                merged[(r, c)] = val

    def cell(r, c):
        v = ws.cell(r, c).value
        return merged.get((r, c), v)

    cases = []
    for r in range(9, 35):
        category = norm(cell(r, 1))
        if category != "AutoTestTool测试工具":
            continue
        group = norm(cell(r, 2))
        sub = norm(cell(r, 3))
        # AutoTestTool 区块：B 列是分组名（EMMCTest / FLASH专项自检），C 列才是具体用例名
        if category == "AutoTestTool测试工具" and sub:
            title = sub
            purpose = sub
            category = category + " / " + group if group else category
        else:
            title = group
            purpose = sub
        if not title:
            continue
        precondition = norm(cell(r, 4))
        steps = norm(cell(r, 5))
        expected = norm(cell(r, 6))
        test_type = norm(cell(r, 7))
        key, auto, default_rounds = EXEC_MAP.get(title, ("manual", False, 1))
        cases.append({
            "id": "TC%02d" % (len(cases) + 1),
            "category": category,
            "title": title,
            "purpose": purpose,
            "precondition": precondition,
            "steps": steps,
            "expected": expected,
            "type": test_type,
            "key": key,
            "auto": auto,
            "default_rounds": default_rounds,
        })
    return cases


TEMPLATE = '''package com.xr.flash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 由 gen_flash_cases.py 从 XR_flash专项测试报告_V2.1.xlsx 生成，请勿手工修改。 */
public final class FlashCases {{

    public static final class Case {{
        public final String id;
        public final String category;
        public final String title;
        public final String purpose;
        public final String precondition;
        public final String steps;
        public final String expected;
        public final String type;
        public final String key;
        public final boolean auto;
        public final int defaultRounds;

        public Case(String id, String category, String title, String purpose,
                    String precondition, String steps, String expected,
                    String type, String key, boolean auto, int defaultRounds) {{
            this.id = id;
            this.category = category;
            this.title = title;
            this.purpose = purpose;
            this.precondition = precondition;
            this.steps = steps;
            this.expected = expected;
            this.type = type;
            this.key = key;
            this.auto = auto;
            this.defaultRounds = defaultRounds;
        }}
    }}

    private static Case c(String id, String category, String title, String purpose,
                          String precondition, String steps, String expected,
                          String type, String key, boolean auto, int defaultRounds) {{
        return new Case(id, category, title, purpose, precondition, steps,
                        expected, type, key, auto, defaultRounds);
    }}

    public static final List<Case> ALL = Arrays.asList(
{cases}
    );

    public static List<Case> autoCases() {{
        List<Case> out = new ArrayList<>();
        for (Case c : ALL) {{
            if (c.auto) out.add(c);
        }}
        return out;
    }}
}}
'''


def java_str(s):
    return json.dumps(s, ensure_ascii=False)


def main():
    cases = load_cases()
    lines = []
    for idx, c in enumerate(cases):
        comma = "" if idx == len(cases) - 1 else ","
        line = (
            "        c({id}, {category}, {title}, {purpose}, {precondition}, "
            "{steps}, {expected}, {type}, {key}, {auto}, {rounds})".format(
                id=java_str(c["id"]),
                category=java_str(c["category"]),
                title=java_str(c["title"]),
                purpose=java_str(c["purpose"]),
                precondition=java_str(c["precondition"]),
                steps=java_str(c["steps"]),
                expected=java_str(c["expected"]),
                type=java_str(c["type"]),
                key=java_str(c["key"]),
                auto="true" if c["auto"] else "false",
                rounds=c["default_rounds"],
            )
        )
        lines.append(line + comma)
    content = TEMPLATE.format(cases="\n".join(lines))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        f.write(content)
    auto = sum(1 for c in cases if c["auto"])
    print("已生成 %d 个用例（自动 %d / 手动 %d）" % (len(cases), auto, len(cases) - auto))
    print(OUT)


if __name__ == "__main__":
    main()

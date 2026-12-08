package com.xr.flash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 由 gen_flash_cases.py 从 XR_flash专项测试报告_V2.1.xlsx 生成，请勿手工修改。 */
public final class FlashCases {

    public static final class Case {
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
                    String type, String key, boolean auto, int defaultRounds) {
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
        }
    }

    private static Case c(String id, String category, String title, String purpose,
                          String precondition, String steps, String expected,
                          String type, String key, boolean auto, int defaultRounds) {
        return new Case(id, category, title, purpose, precondition, steps,
                        expected, type, key, auto, defaultRounds);
    }

    public static final List<Case> ALL = Arrays.asList(
        c("TC01", "AutoTestTool测试工具 / EMMCTest", "文件创建删除压力测试", "文件创建删除压力测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "反复创建和删除文件", "能正常启动测试，测试完成无异常", "必选", "file_create_delete", true, 20),
        c("TC02", "AutoTestTool测试工具 / EMMCTest", "文件夹删除压力测试", "文件夹删除压力测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "反复创建和删除文件", "能正常启动测试，测试完成无异常", "必选", "folder_delete", true, 10),
        c("TC03", "AutoTestTool测试工具 / EMMCTest", "随机读写测试", "随机读写测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "在100MB文件的10000个随机地址上写1KB的数据 并校验", "能正常启动测试，测试完成无异常", "必选", "random_rw", true, 5),
        c("TC04", "AutoTestTool测试工具 / EMMCTest", "顺序读写测试", "顺序读写测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "生成1KB－512MB随机大小 的文件并校验", "能正常启动测试，测试完成无异常", "必选", "sequential_rw", true, 10),
        c("TC05", "AutoTestTool测试工具 / EMMCTest", "文件夹跳变测试", "文件夹跳变测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "随机选择文件生成1000个1－1024KB随机大小的文件", "能正常启动测试，测试完成无异常", "必选", "folder_jump", true, 3),
        c("TC06", "AutoTestTool测试工具 / EMMCTest", "多线程同时写文件测试", "多线程同时写文件测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "100个线程同时对100个1KB文件进行读写操作", "能正常启动测试，测试完成无异常", "必选", "multi_thread", true, 10),
        c("TC07", "AutoTestTool测试工具 / EMMCTest", "读写混合压力测试", "读写混合压力测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "一个线程进行读干扰测试另一个线程随机读写操作", "能正常启动测试，测试完成无异常", "必选", "mixed_rw", true, 3),
        c("TC08", "AutoTestTool测试工具 / EMMCTest", "寿命测试", "寿命测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "写入1GB 文件直到存在剩余150MB，再清除文件", "能正常启动测试，测试完成无异常", "必选", "lifetime", true, 1),
        c("TC09", "AutoTestTool测试工具 / EMMCTest", "睡眠唤醒写入测试（单独测试不插充电器）", "睡眠唤醒写入测试（单独测试不插充电器）", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "息屏休眠两分钟后唤醒，再写入删除1KB文件", "能正常启动测试，测试完成无异常", "可选", "sleep_wake", true, 5),
        c("TC10", "AutoTestTool测试工具 / EMMCTest", "突然掉电测试（单独测试）", "突然掉电测试（单独测试）", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "测试项过程中突然重启手机", "能正常启动测试，测试完成无异常", "可选", "powercut", true, 3),
        c("TC11", "AutoTestTool测试工具 / EMMCTest", "新版寿命测试", "新版寿命测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "按指定规格填充存储，再随机删除生成文件", "能正常启动测试，测试完成无异常", "可选", "new_lifetime", true, 3),
        c("TC12", "AutoTestTool测试工具 / EMMCTest", "文件系统测试", "文件系统测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "测试BufferedResder和mmap的修改主是否实时同步", "能正常启动测试，测试完成无异常", "可选", "fs_sync", true, 10),
        c("TC13", "AutoTestTool测试工具 / EMMCTest", "文件损坏校验测试", "文件损坏校验测试", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "测试熄屏一段时间后，开启UDC时文件是否发生丢失、损坏", "能正常启动测试，测试完成无异常", "可选", "manual_udc", false, 1),
        c("TC14", "AutoTestTool测试工具 / EMMCTest", "文件损坏校验测试2", "文件损坏校验测试2", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中EMMCTest项，可全选测试也可选择单项测试，选择测试项后启动测试", "校验老化应用填充过程中的MD5值是否有变化", "能正常启动测试，测试完成无异常", "可选", "md5_check", true, 5),
        c("TC15", "AutoTestTool测试工具 / FLASH专项自检", "内存填充", "内存填充", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中FLASH专项自检项，进入进行测试", "按测试项自动填充测试内容（填充联系人、SIM卡联系人、短信、通话记录、日历、闹钟），并开始测试", "测试完成，可检测到填充条数是否有异常（如：IMEI、联系人、SIM卡联系人、短信、通话记录、日历、闹钟）", "必选", "manual_fill", false, 1),
        c("TC16", "AutoTestTool测试工具 / FLASH专项自检", "手机模块操作", "手机模块操作", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中FLASH专项自检项，进入进行测试", "按测试项自动填充测试内容，并开始测试", "测试完成，可查看到填充条数是否有异常", "必选", "manual_module", false, 1),
        c("TC17", "AutoTestTool测试工具 / FLASH专项自检", "自动关开机并检测", "自动关开机并检测", "1.PC 安装AutoTestTool测试工具\n2.测试时间关闭自动更新时间，手动改为2022年\n3.选择AutoTestTool测试工具中FLASH专项自检项，进入进行测试", "在手机存储剩余及SD剩余空间下进行自动开关机检测", "可正常自动开关机测试完成，无异常", "必选", "manual_reboot", false, 1)
    );

    public static List<Case> autoCases() {
        List<Case> out = new ArrayList<>();
        for (Case c : ALL) {
            if (c.auto) out.add(c);
        }
        return out;
    }
}

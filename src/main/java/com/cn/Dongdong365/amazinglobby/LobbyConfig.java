/*
Copyright (C) DongServer Team
This program is free software: you can redistribute it and/or modify
it under the terms of the GNU Affero General Public License as published
by the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.
﻿
This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU Affero General Public License for more details.
﻿
You should have received a copy of the GNU Affero General Public License
along with this program. If not, see <https://www.gnu.org/licenses/>.
﻿
Author: Dongdong <hellodong@rustedsvrwiki.de5.net>
Source: DongServer
*/

package com.cn.Dongdong365.amazinglobby;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class LobbyConfig {

    /** 铁锈战争系统消息自下而上堆叠: true=多条按倒序发送使阅读顺序正 (默认) | false=原版顺序 */
    public boolean chatfix = true;
    /** true=多行合并为一条用平台真实换行符分隔走游戏原生换行 | false=逐条单独发 (默认) */
    public boolean enter = false;
    /** 定时检查频率(秒), clamp 1~3600 (默认 60) */
    public int timecheck = 60;
    /** {twelvetime} 的 AM/PM 自定义词: 空=不显示 | "上午/下午"(斜杠分隔, 前=上午后=下午) | 单词=仅下午用 */
    public String ampm = "";

    /** 进服横幅: 按 房主(isAdmin)/玩家 拆分 */
    public Section join;
    /** 开局广播: 发给整房间 */
    public Section start;
    /** 每日定时广播: 到点给整房间发 */
    public TimeBlock timed;
    /** 进服按时段问候: 每个进服玩家按其进服时刻所处时段收到对应文案 (时段=time 为下界, 末条兜底到当天结束) */
    public TimeBlock timeperiod;
    /** 整点报时: 每个整点给整房间发 */
    public Hourly hourly;
    /** 周期广播: 每 minutes 分钟给整房间发一条, messages 多条按序轮流 */
    public Interval interval;
    /** 服务端内置欢迎覆盖: 加载/重载时内存级改写 Data.configServer 的 enterAd/startAd (空串=清空) */
    public Override override;
    /** 磁盘上用的是旧键 bugu (hourly 缺失时回退读取) —— 供调用方提示用户改名; 新键存在时恒为 false */
    public boolean legacyBuguKeyUsed = false;

    public LobbyConfig() {
        join = new Section("join");
        start = new Section("start");
        timed = new TimeBlock();
        timeperiod = new TimeBlock();
        hourly = new Hourly();
        interval = new Interval();
        override = new Override();
    }

    /** 默认值 (与内置模板 config.yml 保持一致: 用于配置文件解析失败回退 + 缺键补齐) */
    public static LobbyConfig defaultConfig() {
        LobbyConfig c = new LobbyConfig();
        c.ampm = "上午/下午";
        c.join.enabled = true;
        c.join.host = Arrays.asList(
                "[AmazingLobby] 🎇欢迎来到 {serverName}! 当前地图: {map} | 在线: {online}/{max}",
                "你是房主，使用 .help 查看房主命令！"
        );
        c.join.player = Arrays.asList(
                "[AmazingLobby] 🎇欢迎来到 {serverName}! 当前地图: {map} | 在线: {online}/{max}",
                "当前服务器正在使用 AmazingLobby 插件！github:https://github.com/Dongdong365/AmazingLobby-RW_HPS"
        );
        c.start.enabled = true;
        c.start.lines = Collections.singletonList("对局已开始, 🌃祝好运!🎉");

        c.timed.enabled = true;
        c.timed.entries.put("test1", entryOf("8:00", "", "", "早安~~~ o(*￣▽￣*)ブ新的一天开始了🌇", "轻松游戏的同时也要注意休息哦~"));
        c.timed.entries.put("test2", entryOf("12:00", "", "", "中午好🏙️！记得休息一下，现在是 {time}", "轻松游戏的同时也要注意休息哦~"));
        c.timed.entries.put("test3", entryOf("18:00", "", "", "晚上好🌃！现在是 {twelvetime}", "轻松游戏的同时也要注意休息哦~"));

        c.timeperiod.enabled = true;
        c.timeperiod.entries.put("testa", entryOf("", "0:00", "8:00", "夜深了🌃，记得早点休息🛌，明天会更美好"));
        c.timeperiod.entries.put("testb", entryOf("", "8:00", "12:00", "早安呀🌇，新的一天，愿你万事顺心😄"));
        c.timeperiod.entries.put("testc", entryOf("", "12:00", "13:59", "午安🏙️，要好好吃饭🍜，养足精神"));
        c.timeperiod.entries.put("testd", entryOf("", "13:59", "17:59", "下午好🌁，愿你轻松游玩，收获好心情🎮"));
        c.timeperiod.entries.put("teste", entryOf("", "17:59", "20:59", "傍晚好🌆，忙碌落幕，来放松一下吧🕹️"));
        c.timeperiod.entries.put("teste2", entryOf("", "20:59", "24:00", "晚上好🌃，享受此刻，愿一切安然🎇"));

        c.hourly.enabled = true;
        c.hourly.message = Collections.singletonList("🔔 现在是 {time}/{twelvetime}，整点报时！轻松游戏的同时也要注意休息哦~");

        c.interval.enabled = true;
        c.interval.minutes = 15;
        c.interval.entries.put("ad1", entryOf("", "", "", "📢 目前人数较少，如果大家有交流渠道请帮忙招募，谢谢！", "📢 房间号xxx.xxx.xxx.xxx:xxxx"));
        c.interval.entries.put("ad2", entryOf("", "", "", "⚠️ 长时间游戏请记得休息, 保护视力"));
        return c;
    }

    /** 条目简写: timed 条目填 time, timeperiod 条目填 start/end, interval 条目全空只填 message。 */
    private static TimedEntry entryOf(String time, String start, String end, String... lines) {
        TimedEntry e = new TimedEntry();
        e.time = time;
        e.start = start;
        e.end = end;
        e.message = new ArrayList<>(Arrays.asList(lines));
        return e;
    }

    public static class Section {
        public final String key;      // join / start
        public boolean enabled = true;
        /** 通用多行: 旧字段, 兼容老配置 (join 下 host/player 都缺时全体走 lines) */
        public List<String> lines = new ArrayList<>();
        /** join: 房主(isAdmin)进服时发的文案; 为空时回退 player */
        public List<String> host = new ArrayList<>();
        /** join: 玩家(非房主)进服时发的文案 */
        public List<String> player = new ArrayList<>();

        public Section(String key) {
            this.key = key;
        }
    }

    /** 每日定时 / 时段问候块: 若干具名条目, 每个条目 time(HH:MM, 24h) + message(多行) */
    public static class TimeBlock {
        public boolean enabled = false;
        /** 保序: 键=条目名 (test1/testa...), 值=条目 */
        public LinkedHashMap<String, TimedEntry> entries = new LinkedHashMap<>();
    }

    public static class TimedEntry {
        /** "HH:MM" 24 时制; timed 定点广播的到点时刻 (解析失败/缺省该条目跳过) */
        public String time = "";
        /** "HH:MM" 24 时制; timeperiod 时段起点 (含), 缺省=0:00 (仅 timeperiod 用) */
        public String start = "";
        /** "HH:MM" 24 时制; timeperiod 时段终点 (不含, 24:00=到当天结束), 缺省=24:00 (仅 timeperiod 用) */
        public String end = "";
        /** 文案多行 (hourly 用单条时此处也兼容单串) */
        public List<String> message = new ArrayList<>();
    }

    /** 整点报时: 单个 message (多行), enabled 开关 */
    public static class Hourly {
        public boolean enabled = false;
        public List<String> message = new ArrayList<>();
    }

    /** 周期广播: 每 minutes 分钟 (对齐 0:00 起) 轮发一条; 若干具名条目按序轮流 (发完回第一条) */
    public static class Interval {
        public boolean enabled = false;
        /** 周期(分钟), clamp 1~600; 越界/非法回 15 */
        public int minutes = 15;
        /** 保序: 键=条目名 (ad1/ad2...), 值=条目; 每轮按序轮发一个条目 */
        public LinkedHashMap<String, TimedEntry> entries = new LinkedHashMap<>();
    }

    /** 服务端内置欢迎覆盖: 启用后插件按所写值内存级改写 Data.configServer 的 enterAd/startAd */
    public static class Override {
        /** false=不动服务端配置 (默认) | true=加载/重载时改写 enterAd 与 startAd */
        public boolean enabled = false;
        /** 进服时服务端发给单个玩家的欢迎语改写值 (空串=清空) */
        public String enterAd = "";
        /** 开局时服务端发给整房间的广播改写值 (空串=清空) */
        public String startAd = "";
        /** enterAd 键在配置文件中是否显式写出; 只有写出 (含空串) 时 enabled 才真正改写该项 */
        public boolean enterAdSet = false;
        /** startAd 键在配置文件中是否显式写出; 只有写出 (含空串) 时 enabled 才真正改写该项 */
        public boolean startAdSet = false;
    }

    // ==================== YAML 加载 ====================

    /**
     * 从 file 加载配置。文件不存在时先释放内置模板再加载 (touplist 同款行为)。
     * 解析失败返回 null (由调用方记录并回退默认配置; 不抛异常, 也不带病补齐键)。
     */
    public static LobbyConfig load(File file) {
        if (!file.exists() && releaseDefaultConfig(file)) {
            // 模板已释放, 继续走解析
        }
        Map<?, ?> m;
        try {
            // 允许重名键: 用户工作流是"复制整段自行增删", 偶发重名不应炸掉整份配置
            // (重名时后者生效, 与 YAML 直觉一致)。snakeyaml 2.2 默认遇重名抛异常, 需显式放开。
            LoaderOptions lo = new LoaderOptions();
            lo.setAllowDuplicateKeys(true);
            Yaml yaml = new Yaml(lo);
            try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
                m = yaml.load(reader);
            }
            if (m == null) {
                m = new HashMap<>();
            }
        } catch (Exception e) {
            return null;
        }
        LobbyConfig c = apply(c0(), m);
        try {
            ensureAllConfigKeysPresent(file, m);
        } catch (IOException e) {
            // 补齐失败不影响运行时, 缺键走默认值
        }
        return c;
    }

    private static LobbyConfig c0() {
        return defaultConfig();
    }

    private static LobbyConfig apply(LobbyConfig c, Map<?, ?> m) {
        c.chatfix = firstBool(m, "chatfix", c.chatfix);
        c.enter = firstBool(m, "enter", c.enter);
        c.timecheck = firstInt(m, "timecheck", c.timecheck);
        c.ampm = firstStr(m, "ampm", c.ampm);
        c.join = readSection(m, "join", c.join);
        c.start = readSection(m, "start", c.start);
        c.timed = readTimeBlock(m.get("timed"), c.timed);
        c.timeperiod = readTimeBlock(m.get("timeperiod"), c.timeperiod);
        // 整点报时: 新键 hourly; 旧键 bugu 仍兼容 (hourly 缺省时回退), 供老配置平滑迁移
        Object hourlyObj = m.get("hourly");
        if (hourlyObj == null) {
            Object legacy = m.get("bugu");
            if (legacy != null) {
                hourlyObj = legacy;
                c.legacyBuguKeyUsed = true;
            }
        }
        c.hourly = readHourly(hourlyObj, c.hourly);
        c.interval = readInterval(m.get("interval"), c.interval);
        c.override = readOverride(m.get("override"), c.override);
        return c;
    }

    @SuppressWarnings("unchecked")
    private static Section readSection(Map<?, ?> m, String key, Section def) {
        Section s = new Section(key);
        Object obj = m.get(key);
        if (obj instanceof Map) {
            Map<?, ?> sm = (Map<?, ?>) obj;
            s.enabled = firstBool(sm, "enabled", def.enabled);
            s.lines = readLines(sm.get("lines"));
            s.host = readLines(sm.get("host"));
            s.player = readLines(sm.get("player"));
        } else {
            s.enabled = def.enabled;
            s.lines = new ArrayList<>(def.lines);
            s.host = new ArrayList<>(def.host);
            s.player = new ArrayList<>(def.player);
        }
        return s;
    }

    @SuppressWarnings("unchecked")
    private static TimeBlock readTimeBlock(Object obj, TimeBlock def) {
        TimeBlock b = new TimeBlock();
        b.entries = new LinkedHashMap<>();
        if (obj instanceof Map) {
            Map<?, ?> bm = (Map<?, ?>) obj;
            b.enabled = firstBool(bm, "enabled", def.enabled);
            for (Map.Entry<?, ?> e : bm.entrySet()) {
                String name = String.valueOf(e.getKey());
                if ("enabled".equals(name)) continue;   // 开关已单独读, 不是条目
                Object v = e.getValue();
                TimedEntry te = new TimedEntry();
                if (v instanceof Map) {
                    Map<?, ?> em = (Map<?, ?>) v;
                    te.time = firstStr(em, "time", "");
                    te.start = firstStr(em, "start", "");
                    te.end = firstStr(em, "end", "");
                    te.message = readLines(em.get("message"));
                }
                // 空条目跳过: timed 需要 time, timeperiod 需要 start 或 end; message 空不算空条目
                boolean blank = te.time.isEmpty() && te.start.isEmpty() && te.end.isEmpty();
                if (blank) continue;
                b.entries.put(name, te);
            }
        } else {
            b.enabled = def.enabled;
        }
        return b;
    }

    @SuppressWarnings("unchecked")
    private static Hourly readHourly(Object obj, Hourly def) {
        Hourly b = new Hourly();
        if (obj instanceof Map) {
            Map<?, ?> bm = (Map<?, ?>) obj;
            b.enabled = firstBool(bm, "enabled", def.enabled);
            b.message = readLines(bm.get("message"));
        } else {
            b.enabled = def.enabled;
        }
        return b;
    }

    @SuppressWarnings("unchecked")
    private static Interval readInterval(Object obj, Interval def) {
        Interval b = new Interval();
        b.entries = new LinkedHashMap<>();
        if (obj instanceof Map) {
            Map<?, ?> bm = (Map<?, ?>) obj;
            b.enabled = firstBool(bm, "enabled", def.enabled);
            b.minutes = firstInt(bm, "minutes", def.minutes);
            for (Map.Entry<?, ?> e : bm.entrySet()) {
                String name = String.valueOf(e.getKey());
                if ("enabled".equals(name) || "minutes".equals(name)) continue;   // 非条目键
                Object v = e.getValue();
                TimedEntry te = new TimedEntry();
                if (v instanceof Map) {
                    Map<?, ?> em = (Map<?, ?>) v;
                    te.message = readLines(em.get("message"));
                } else if (v != null) {
                    te.message = readLines(v);   // 直接写成一个字符串/列表也兼容
                }
                if (te.message.isEmpty()) continue;   // 空条目跳过
                b.entries.put(name, te);
            }
        } else {
            b.enabled = def.enabled;
        }
        return b;
    }

    @SuppressWarnings("unchecked")
    private static Override readOverride(Object obj, Override def) {
        Override o = new Override();
        if (obj instanceof Map) {
            Map<?, ?> om = (Map<?, ?>) obj;
            o.enabled = firstBool(om, "enabled", def.enabled);
            // 键存在即改写 (含空串=清空); 缺键保留服务端原值 —— 用 *Set 标记区分
            Object enterAd = om.get("enterAd");
            o.enterAdSet = enterAd != null;
            o.enterAd = enterAd == null ? "" : String.valueOf(enterAd);
            Object startAd = om.get("startAd");
            o.startAdSet = startAd != null;
            o.startAd = startAd == null ? "" : String.valueOf(startAd);
        } else {
            o.enabled = def.enabled;
            o.enterAd = def.enterAd;
            o.startAd = def.startAd;
        }
        return o;
    }

    /** 读取 int 配置: 数字直接取; 字符串数字解析; 越界/非法回默认 (touplist 同款容错)。 */
    private static int firstInt(Map<?, ?> m, String k, int def) {
        Object v = m.get(k);
        if (v == null) return def;
        if (v instanceof Number) return ((Number) v).intValue();
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (Exception ignored) {
            return def;
        }
    }

    private static List<String> readLines(Object obj) {
        List<String> out = new ArrayList<>();
        if (obj instanceof List) {
            for (Object item : (List<?>) obj) {
                if (item != null) {
                    out.add(item.toString());
                }
            }
        } else if (obj != null) {
            out.add(obj.toString());
        }
        return out;
    }

    /** 读取字符串配置。容错: 磁盘上某键被写成裸整数/布尔时按字面量回读, 避免强转崩溃 (touplist 同款)。 */
    private static String firstStr(Map<?, ?> m, String k, String def) {
        Object v = m.get(k);
        if (v == null) return def;
        String s = v instanceof String ? (String) v : v.toString();
        return s.isEmpty() ? def : s;
    }

    private static boolean firstBool(Map<?, ?> m, String k, boolean def) {
        Object v = m.get(k);
        if (v instanceof Boolean) return (Boolean) v;
        if (!(v instanceof String)) return def;
        String s = ((String) v).trim();
        return s.equalsIgnoreCase("true") || s.equalsIgnoreCase("yes") || s.equalsIgnoreCase("on");
    }

    /**
     * 权威配置键清单 —— 任意一个新字段只需要在这里声明默认值,
     * 下次载入时若 config.yml 缺少该键会自动在末尾追加, 无需单独写补丁方法。
     */
    private static final Map<String, Object> ALL_CONFIG_KEYS_SCHEMA;
    static {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("chatfix", Boolean.TRUE);
        map.put("enter", Boolean.FALSE);
        map.put("timecheck", 60);
        map.put("ampm", "上午/下午");
        map.put("join", "section");
        map.put("start", "section");
        map.put("timed", "timeblock");
        map.put("timeperiod", "timeblock");
        map.put("hourly", "hourly");
        map.put("interval", "interval");
        map.put("override", "override");
        ALL_CONFIG_KEYS_SCHEMA = Collections.unmodifiableMap(map);
    }

    /**
     * 检查 config.yml 是否包含全部已知顶层键; 缺失时在文件末尾追加默认值。
     * 不覆盖已有内容、不动注释和格式, 仅做增量补全。
     */
    private static void ensureAllConfigKeysPresent(File file, Map<?, ?> loaded) throws IOException {
        StringBuilder missing = new StringBuilder();
        for (Map.Entry<String, Object> entry : ALL_CONFIG_KEYS_SCHEMA.entrySet()) {
            if (!loaded.containsKey(entry.getKey())) {
                // 老配置仍写旧键 bugu 的: 解析器已回退兼容, 不追加 hourly 段 (避免同文件出现两个整点报时段);
                // 提示用户把 bugu 改名为 hourly 即可。
                if ("hourly".equals(entry.getKey()) && loaded.containsKey("bugu")) {
                    continue;
                }
                missing.append(formatYamlLine(entry.getKey(), entry.getValue()));
            }
        }
        if (missing.length() > 0) {
            Files.write(file.toPath(), ("\n" + missing).getBytes(StandardCharsets.UTF_8),
                    java.nio.file.StandardOpenOption.APPEND);
        }
    }

    /** 为自动追加场景格式化默认值 (字符串一律带引号)。 */
    private static String formatYamlLine(String key, Object value) {
        if ("section".equals(value)) {
            LobbyConfig def = defaultConfig();
            Section s = key.equals("join") ? def.join : def.start;
            StringBuilder sb = new StringBuilder();
            sb.append(key).append(":\n");
            sb.append("  enabled: ").append(s.enabled ? "true" : "false").append('\n');
            if (key.equals("join")) {
                appendList(sb, "  host", s.host);
                appendList(sb, "  player", s.player);
            }
            appendList(sb, "  lines", s.lines);
            return sb.toString();
        }
        if ("timeblock".equals(value)) {
            LobbyConfig def = defaultConfig();
            TimeBlock b = key.equals("timed") ? def.timed : def.timeperiod;
            StringBuilder sb = new StringBuilder();
            sb.append(key).append(":\n");
            sb.append("  enabled: ").append(b.enabled ? "true" : "false").append('\n');
            for (java.util.Map.Entry<String, TimedEntry> en : b.entries.entrySet()) {
                TimedEntry e = en.getValue();
                sb.append("  ").append(en.getKey()).append(":\n");
                if (!e.time.isEmpty()) sb.append("    time: ").append(formatYamlValue(e.time)).append('\n');
                if (!e.start.isEmpty()) sb.append("    start: ").append(formatYamlValue(e.start)).append('\n');
                if (!e.end.isEmpty()) sb.append("    end: ").append(formatYamlValue(e.end)).append('\n');
                appendList(sb, "    message", e.message);
            }
            return sb.toString();
        }
        if ("hourly".equals(value)) {
            LobbyConfig def = defaultConfig();
            Hourly b = def.hourly;
            return key + ":\n"
                    + "  enabled: " + (b.enabled ? "true" : "false") + "\n"
                    + "  message: " + formatYamlValue(b.message.isEmpty() ? "" : b.message.get(0)) + "\n";
        }
        if ("interval".equals(value)) {
            LobbyConfig def = defaultConfig();
            Interval b = def.interval;
            StringBuilder sb = new StringBuilder();
            sb.append(key).append(":\n");
            sb.append("  enabled: ").append(b.enabled ? "true" : "false").append('\n');
            sb.append("  minutes: ").append(b.minutes).append('\n');
            for (java.util.Map.Entry<String, TimedEntry> en : b.entries.entrySet()) {
                TimedEntry e = en.getValue();
                sb.append("  ").append(en.getKey()).append(":\n");
                appendList(sb, "    message", e.message);
            }
            return sb.toString();
        }
        if ("override".equals(value)) {
            LobbyConfig def = defaultConfig();
            Override b = def.override;
            StringBuilder sb = new StringBuilder();
            sb.append(key).append(":\n");
            sb.append("  enabled: ").append(b.enabled ? "true" : "false").append('\n');
            // 追加段只写 enabled 总开关: enterAd/startAd 缺省=不改写服务端原值, 需要改写时再手动补行
            return sb.toString();
        }
        return key + ": " + formatYamlValue(value) + "\n";
    }

    /** 追加一个 YAML 字符串列表块 (前缀含缩进, 如 "  host")。 */
    private static void appendList(StringBuilder sb, String header, List<String> lines) {
        sb.append(header).append(":\n");
        if (lines == null || lines.isEmpty()) {
            sb.append("    []\n");
            return;
        }
        for (String line : lines) {
            sb.append("    - ").append(formatYamlValue(line)).append('\n');
        }
    }

    // ==================== YAML 保存 (原位重写, 保留注释) ====================

    /**
     * 把当前内存值写回 file: 逐行扫描, 只重写已知键 (chatfix / enter /
     * 各 section 的 enabled / 各 section 的 lines 块), 注释行与未知行原样保留;
     * 缺失键由 ensureAllConfigKeysPresent 在下次 load 时追加。
     */
    public void save(File file) throws IOException {
        List<String> in = new ArrayList<>(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8));
        List<String> out = new ArrayList<>();
        String section = null; // null=顶层, 否则为当前 section 名

        int i = 0;
        while (i < in.size()) {
            String line = in.get(i);
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) {
                out.add(line);
                i++;
                continue;
            }
            boolean top = !line.startsWith(" ") && !line.startsWith("\t");
            String keyWord = t.split(":", 2)[0];

            if (top) {
                switch (keyWord) {
                    case "join":
                    case "start":
                        section = keyWord;
                        out.add(line);
                        i++;
                        continue;
                    default:
                        section = null;
                        out.add(line);
                        i++;
                        continue;
                }
            }

            // 缩进行 (属于当前 section)
            if (section != null && keyWord.equals("enabled")) {
                out.add(rewriteScalar(line, sectionEnabled(section) ? "true" : "false"));
                i++;
                continue;
            }
            if (section != null && keyWord.equals("lines")) {
                String indent = leadingWhitespace(line);
                out.add(line); // 保留 "lines:" 行
                for (String item : sectionLines(section)) {
                    out.add(indent + "  - " + formatYamlValue(item));
                }
                // 跳过磁盘上旧的列表项行
                i++;
                while (i < in.size()) {
                    String nt = in.get(i).trim();
                    if (nt.startsWith("-")) {
                        i++;
                        continue;
                    }
                    break;
                }
                continue;
            }
            out.add(line);
            i++;
        }

        StringBuilder sb = new StringBuilder();
        for (String l : out) {
            sb.append(l).append('\n');
        }
        Files.write(file.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private boolean sectionEnabled(String key) {
        return key.equals("join") ? join.enabled : start.enabled;
    }

    private List<String> sectionLines(String key) {
        return key.equals("join") ? join.lines : start.lines;
    }

    /** 重写标量行: 保留前导空白与键名, 替换冒号后的值 */
    private static String rewriteScalar(String line, String value) {
        return line.substring(0, line.indexOf(':') + 1) + " " + value;
    }

    private static String leadingWhitespace(String line) {
        int n = 0;
        while (n < line.length() && Character.isWhitespace(line.charAt(n))) {
            n++;
        }
        return line.substring(0, n);
    }

    /** 把 Java 值渲染成合法 YAML 标量: 字符串加双引号 (touplist 同款规则)。 */
    private static String formatYamlValue(Object v) {
        if (v == null) return "~";
        if (v instanceof Boolean) return v.toString();
        if (v instanceof Number) return v.toString();
        String s = v.toString();
        s = s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
        return "\"" + s + "\"";
    }

    /** 把内置 resources/config.yml 模板释放到目标路径, 返回是否成功。 */
    public static boolean releaseDefaultConfig(File target) {
        try (InputStream in = LobbyConfig.class.getResourceAsStream("/config.yml")) {
            if (in == null) {
                return false;
            }
            Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}

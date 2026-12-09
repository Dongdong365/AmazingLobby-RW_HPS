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

import net.rwhps.server.data.bean.BeanServerConfig;
import net.rwhps.server.data.global.Data;
import net.rwhps.server.func.StrCons;
import net.rwhps.server.game.event.EventManage;
import net.rwhps.server.game.event.core.EventListenerHost;
import net.rwhps.server.game.event.game.PlayerJoinEvent;
import net.rwhps.server.game.event.game.ServerGameStartEvent;
import net.rwhps.server.game.headless.core.AbstractGameModule;
import net.rwhps.server.game.player.PlayerHess;
import net.rwhps.server.game.room.ServerRoom;
import net.rwhps.server.plugin.Plugin;
import net.rwhps.server.util.annotations.core.EventListenerHandler;
import net.rwhps.server.util.file.FileUtils;
import net.rwhps.server.util.game.command.CommandHandler;
import net.rwhps.server.util.log.Log;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class AmazingLobbyPlugin extends Plugin {

    /**
     * 配置文件: 插件数据目录下的 config.yml (YAML, 支持 # 行注释, touplist 同款习惯)。
     * 框架按 pluginDataFileUtils 注入, 实际路径为 服务端工作目录/data/plugins/amazinglobby/config.yml,
     * 即落在插件自己的文件夹里, 而非服务端根目录。首启自动生成。
     */
    private static final String CONFIG_FILE = "config.yml";
    private static final String TAG = "[AmazingLobby] ";

    private volatile LobbyConfig config = LobbyConfig.defaultConfig();
    private BannerListener listener;

    // ==================== 定时器 (timed 定点广播 + hourly 整点报时) ====================
    private volatile ScheduledExecutorService timer;
    /** hourly: 最近一次报时的整点 (同小时不重发; 跨小时才可能再发) */
    private final java.util.concurrent.atomic.AtomicReference<LocalDateTime> lastHourlyFired = new java.util.concurrent.atomic.AtomicReference<>(null);
    /** timed: 条目名 -> 该条目最近一次实际发出的日期 (同一天同一条目不重发) */
    private final Map<String, LocalDate> lastTimedFired = new LinkedHashMap<>();
    /** interval: 最近一次广播的轮次号 (slot = 当天秒数 / (minutes*60)); 同轮不重发 */
    private final java.util.concurrent.atomic.AtomicInteger lastIntervalSlot = new java.util.concurrent.atomic.AtomicInteger(-1);
    /** interval: 轮流指针, 每次实际发出时 +1 */
    private final java.util.concurrent.atomic.AtomicInteger intervalCursor = new java.util.concurrent.atomic.AtomicInteger(0);

    // ==================== 插件生命周期 ====================

    @Override
    public void onEnable() {
        loadConfig();
        Log.info(TAG + "插件已加载: join=" + (config.join.enabled ? "开" : "关")
                + " / start=" + (config.start.enabled ? "开" : "关")
                + " / 定时=" + (config.timed.enabled ? "开(" + config.timed.entries.size() + "条)" : "关")
                + " / 整点报时=" + (config.hourly.enabled ? "开" : "关")
                + " / 周期广播=" + (config.interval.enabled ? "开(" + config.interval.minutes + "分钟/" + config.interval.entries.size() + "条轮流)" : "关")
                + " (配置文件: " + configFilePath() + ")");
        restartTimer();
    }

    @Override
    public void onDisable() {
        stopTimer();
    }

    /**
     * 框架在 ServerHessLoadEvent (房间启动) 时调用, 把监听器挂到房间事件系统。
     * 与内置 PlayerBindMain.registerEvents 相同的标准机制。
     */
    @Override
    public void registerEvents(EventManage eventManage) {
        listener = new BannerListener();
        eventManage.registerListener(listener);
    }

    /**
     * 注册控制台命令 (Data.SERVER_COMMAND), 用法:
     *   amazinglobby banner set [AmazingLobby] 广告位招租 \n 详细信息见聊天栏
     */
    @Override
    public void registerCoreCommands(CommandHandler handler) {
        handler.register("amazinglobby", "[子命令] [操作] [文案...]", "AmazingLobby LOBBY插件",
                new CommandHandler.CommandRunner<StrCons>() {
                    @Override
                    public void accept(String[] args, StrCons log) {
                        if (log == null) {
                            log = Data.defPrint;
                        }
                        handleCommand(args, log);
                    }
                });
    }

    // ==================== 控制台命令 ====================

    private void handleCommand(String[] args, StrCons log) {
        if (args == null || args.length == 0) {
            printHelp(log);
            return;
        }
        switch (args[0].toLowerCase()) {
            case "status": {
                log.invoke(TAG + "join=" + sectionSummary(config.join, "join")
                        + " | start=" + sectionSummary(config.start, "start"));
                break;
            }
            case "reload": {
                loadConfig();
                restartTimer();   // 按新 timecheck 重挂, 已触发记录不清 (防重载重发)
                log.invoke(TAG + "配置已重新加载: " + configFilePath());
                break;
            }
            case "banner":
                applySection(config.join, "banner", argslice(args, 1), log);
                break;
            case "start":
                applySection(config.start, "start", argslice(args, 1), log);
                break;
            default:
                printHelp(log);
                break;
        }
    }

    /** amazinglobby banner|start <show|on|off|set ...|add ...|clear> */
    private void applySection(LobbyConfig.Section section, String label, String[] rest, StrCons log) {
        if (rest.length == 0) {
            showSection(section, label, log);
            return;
        }
        String sub = rest[0].toLowerCase();
        switch (sub) {
            case "show":
                showSection(section, label, log);
                return;
            case "on":
                section.enabled = true;
                break;
            case "off":
                section.enabled = false;
                break;
            case "clear":
                section.lines.clear();
                break;
            case "add": {
                String line = String.join(" ", Arrays.copyOfRange(rest, 1, rest.length)).trim();
                if (line.isEmpty()) {
                    log.invoke(TAG + "add 需要至少一个词: amazinglobby " + label + " add <内容...>");
                    return;
                }
                section.lines.add(line);
                break;
            }
            case "set": {
                String all = String.join(" ", Arrays.copyOfRange(rest, 1, rest.length));
                section.lines = splitLines(all);
                section.enabled = !section.lines.isEmpty();
                break;
            }
            default:
                log.invoke(TAG + "未知子命令 '" + sub + "', 可用: show | on | off | set <内容...> | add <内容...> | clear");
                return;
        }
        saveConfig();
        log.invoke(TAG + "[" + label + "] " + sectionSummary(section, label));
    }

    private void showSection(LobbyConfig.Section section, String label, StrCons log) {
        log.invoke(TAG + "[" + label + "] " + sectionSummary(section, label));
        List<String> lines = currentLines(section);
        for (int i = 0; i < lines.size(); i++) {
            log.invoke(mfSafe("    " + (i + 1) + ". " + lines.get(i)));
        }
    }

    private void printHelp(StrCons log) {
        log.invoke(TAG + "== 命令帮助 ==");
        log.invoke("amazinglobby status                        显示当前配置");
        log.invoke("amazinglobby reload                        从磁盘重新加载配置文件");
        log.invoke("amazinglobby banner  <show|on|off|set|add|clear>   进服横幅 (所有进服玩家)");
        log.invoke("amazinglobby start   <show|on|off|set|add|clear>   开局广播 (整房间)");
        log.invoke("");
        log.invoke("推荐使用配置文件编辑，命令编辑较为繁杂");
    }

    private static String[] argslice(String[] args, int from) {
        return Arrays.copyOfRange(args, from, args.length);
    }

    /**
     * MessageFormat 转义: RW-HPS 的 Log.clog (defPrint) 会把每行控制台文本喂给 java.text.MessageFormat,
     * 字面 {占位符} (花括号后跟非数字) 会触发 "can't parse argument number" 崩溃。
     * 转义规则 (java.text.MessageFormat): ' → '' , { → '{ , } → '}' ; 转义后再 format 可还原原文。
     * 仅用于日志/帮助文本 (走 Log.clog); 发给玩家的横幅文案走 sendSystemMessage, 不经 MessageFormat, 勿转义。
     */
    private static String mfSafe(String s) {
        if (s == null) return s;
        String out = s.replace("'", "''");
        out = out.replace("{", "'{");
        out = out.replace("}", "'}");
        return out;
    }

    /** 把 "a \\n b" 形式的字面量反斜杠n拆成多行 */
    private static List<String> splitLines(String text) {
        List<String> out = new ArrayList<>();
        if (text != null && !text.isEmpty()) {
            for (String line : text.split("\\\\n", -1)) {
                line = line.trim();
                if (!line.isEmpty()) {
                    out.add(line);
                }
            }
        }
        return out;
    }

    /** 返回该 section 当前生效的横幅行 (LobbyConfig.load 已保证非 null; 清空后为空列表) */
    private static List<String> currentLines(LobbyConfig.Section section) {
        List<String> lines = section.lines;
        if (lines == null) {
            return java.util.Collections.emptyList();
        }
        return lines;
    }

    private static String sectionSummary(LobbyConfig.Section section, String label) {
        String state = section.enabled ? "开" : "关";
        int count = section.lines == null ? 0 : section.lines.size();
        return state + " (" + count + " 行)";
    }

    // ==================== 配置文件 ====================

    private String configFilePath() {
        try {
            return configFile().getPath();
        } catch (Exception e) {
            return "(无法定位)";
        }
    }

    private FileUtils configFile() {
        return pluginDataFileUtils.toFile(CONFIG_FILE);
    }

    private void loadConfig() {
        File f = configFile().getFile();
        if (!f.exists()) {
            config = LobbyConfig.defaultConfig();
            saveConfig();
            Log.warn(TAG + "未检测到配置文件！已生成默认配置文件 " + f.getPath() + "（来自内置模板或代码默认值）注意自行先设置一遍，以免遇到意料之外的问题。");
            return;
        }
        LobbyConfig loaded = LobbyConfig.load(f);
        if (loaded == null) {
            Log.error(TAG + "配置文件解析失败, 建议备份后删除配置文件重新生成。本次使用默认配置: " + f.getPath());
            loaded = LobbyConfig.defaultConfig();
        }
        config = loaded;
        if (loaded.legacyBuguKeyUsed) {
            Log.warn(TAG + "配置使用了旧键 `bugu` (已改名 `hourly`), 本次已按旧键读取; 建议把 config.yml 里的 `bugu` 段改名为 `hourly`。");
        }
        applyOverride();
        Log.debug(TAG + "配置加载成功: " + f.getPath());
    }

    /**
     * override: 启用时用 copy() 替换内存里的服务端 Data.configServer (纯内存, 不回写管理员的
     * ConfigServer.json; 服务端重启后框架重读 JSON, 本方法在每次 onEnable/reload 都会再执行, 覆盖自动恢复)。
     * 只覆盖配置里显式写出的键 (空串=清空), 没写出的保留服务端原值。
     * 两个必做动作:
     *  1. copy() 是全参 21 位调用, 顺序即 BeanServerConfig 声明顺序 (见下方行内注释);
     *     框架升级 Server-All.jar 加字段时这里会编译报错, 按新顺序补齐即可。
     *  2. copy() 新实例不带 @Transient 的 bindFile 绑定 (管理端 save() 落盘要用的 FileUtils),
     *     必须重新 bindFile(Companion 共享的文件), 否则服务端保存配置时抛 LateinitPropertyAccessException。
     */
    private void applyOverride() {
        LobbyConfig.Override o = config.override;
        if (o == null || !o.enabled) {
            return;
        }
        if (!o.enterAdSet && !o.startAdSet) {
            Log.warn(TAG + "override 已启用, 但未写出 enterAd/startAd (注释掉的键不算), 服务端内置欢迎未改动");
            return;
        }
        BeanServerConfig cur = Data.configServer;
        BeanServerConfig copy = cur.copy(
                cur.getServerID(),                                  // serverID
                o.enterAdSet ? o.enterAd : cur.getEnterAd(),        // enterAd
                o.startAdSet ? o.startAd : cur.getStartAd(),        // startAd
                cur.getMaxPlayerJoinAd(),                           // maxPlayerJoinAd
                cur.getStartPlayerJoinAd(),                         // startPlayerJoinAd
                cur.getPasswd(),                                    // passwd
                cur.getMaxPlayer(),                                  // maxPlayer
                cur.getOneAdmin(),                                  // oneAdmin
                cur.getStartMinPlayerSize(),                        // startMinPlayerSize
                cur.getAutoStartMinPlayerSize(),                    // autoStartMinPlayerSize
                cur.getMaxGameIngTime(),                            // maxGameIngTime
                cur.getMaxOnlyAIGameIngTime(),                      // maxOnlyAIGameIngTime
                cur.getEnableAI(),                                   // enableAI
                cur.getMaxMessageLen(),                              // maxMessageLen
                cur.getMaxUnit(),                                    // maxUnit
                cur.getDefIncome(),                                  // defIncome
                cur.isAfk(),                                         // isAfk
                cur.getMuteAll(),                                    // muteAll
                cur.getTurnStoneIntoGold(),                          // turnStoneIntoGold
                cur.getModsLoadErrorPrint(),                         // modsLoadErrorPrint
                cur.getSaveRePlayFile()                              // saveRePlayFile
        );
        copy.bindFile(BeanServerConfig.Companion.getFileUtils());   // 重新绑定落盘文件 (copy 不带 @Transient 的 bindFile)
        Data.configServer = copy;
        Log.info(TAG + "已覆盖服务端内置欢迎: enterAd->"
                + (o.enterAdSet ? (o.enterAd.isEmpty() ? "(清空)" : o.enterAd) : "(保留)")
                + " / startAd->"
                + (o.startAdSet ? (o.startAd.isEmpty() ? "(清空)" : o.startAd) : "(保留)"));
    }

    private void saveConfig() {
        File f = configFile().getFile();
        try {
            if (!f.exists()) {
                // 磁盘上没有配置文件: 先释放内置模板 (带注释), 再原位写值
                if (!LobbyConfig.releaseDefaultConfig(f)) {
                    f.getParentFile().mkdirs();
                    java.nio.file.Files.createFile(f.toPath());
                }
            }
            config.save(f);
        } catch (Exception e) {
            Log.error(TAG + "保存配置失败", e);
        }
    }

    // ==================== 事件监听 (横幅注入核心) ====================

    /**
     * 监听器类。框架通过反射扫描本类上标注 @EventListenerHandler 的公开方法,
     * 参数类型必须是具体事件类 (AbstractEventManage.registerListener)。
     */
    class BannerListener implements EventListenerHost {

        /** 监听方法抛出未处理异常时由框架回调 (实现 EventListenerHost 的强制要求) */
        @Override
        public void handleException(Throwable exception) {
            Log.error(TAG + "横幅事件处理异常", exception);
        }

        /** 玩家进服 (PlayerConnectX 在玩家连接成功时 fire 该事件) */
        @EventListenerHandler
        public void onPlayerJoin(PlayerJoinEvent event) {
            try {
                PlayerHess player = event.getPlayer();
                ServerRoom room = safeRoom(event.getGameModule());

                // 进服横幅: 房主(isAdmin)发 host 文案, 为空时沿用 player 文案; 其余玩家发 player 文案
                if (config.join.enabled) {
                    List<String> finalLines = isHost(player)
                            ? pickOrFallback(config.join.host, config.join.player)
                            : config.join.player;
                    emitLines(player, finalLines, room);
                }

                // 进服按时段问候: 按当前时刻落一个时段, 只发进服者一次
                if (config.timeperiod.enabled && !config.timeperiod.entries.isEmpty()) {
                    LobbyConfig.TimedEntry hit = timeperiodEntryForNow();
                    if (hit != null && !hit.message.isEmpty()) {
                        emitLines(player, hit.message, room);
                    }
                }
            } catch (Throwable t) {
                Log.error(TAG + "发送进服横幅失败", t);
            }
        }

        /** 房主判定: 框架创建者/管理标识 (oneAdmin 下首位进服者自动为 admin)。 */
        private boolean isHost(PlayerHess player) {
            try {
                return player != null && player.isAdmin();
            } catch (Exception e) {
                return false;
            }
        }

        /** host 列表为空时沿用 player 文案 (批注: 上面要给房主的文案是空的, 就发玩家的) */
        private List<String> pickOrFallback(List<String> host, List<String> player) {
            if (host != null && !host.isEmpty()) return host;
            return player == null ? java.util.Collections.emptyList() : player;
        }

        /**
         * 当前时刻所属时段条目 (timeperiod):
         *  - 新式: 条目显式写 start/end, 区间 [start, end) 左闭右开 (如 8:00~11:59);
         *    end 缺省或 24:00 = 到当天结束, start 缺省 = 0:00;
         *  - 旧式: 只写 time 的条目按"分界点"兼容 (time=start, 区间到 24:00), 行为同旧版.
         * 区间按 start 升序匹配, 重叠时"更晚开始的 (更窄的) 区间"优先; 无命中返回 null.
         * 不支持跨午夜 (start > end 的区间视为无效跳过).
         */
        private LobbyConfig.TimedEntry timeperiodEntryForNow() {
            int nowMin = LocalTime.now().getHour() * 60 + LocalTime.now().getMinute();
            List<LobbyConfig.TimedEntry> list = new ArrayList<>(config.timeperiod.entries.values());
            list.sort(java.util.Comparator.comparingInt(e -> periodStartMin(e)));
            LobbyConfig.TimedEntry hit = null;
            for (LobbyConfig.TimedEntry e : list) {
                int s = periodStartMin(e);
                int endMin = periodEndMin(e);
                if (s >= endMin) continue;        // 空区间/跨午夜: 无效, 跳过
                if (nowMin >= s && nowMin < endMin) hit = e;   // 升序遍历, 后匹配 (更晚起点) 覆盖
            }
            return hit;
        }

        /** 时段起点: 新式 start (缺省 0:00); 旧式回退 time (分界点); 都缺省 0:00。 */
        private int periodStartMin(LobbyConfig.TimedEntry e) {
            if (!e.start.isEmpty() || !e.end.isEmpty()) {
                return parsePeriodTime(e.start, 0);
            }
            return parseMinutes(e.time);
        }

        /** 时段终点: 新式 end (缺省/24:00 = 1440 到当天结束); 旧式到当天结束。 */
        private int periodEndMin(LobbyConfig.TimedEntry e) {
            if (!e.start.isEmpty() || !e.end.isEmpty()) {
                return parsePeriodTime(e.end, 1440);
            }
            return 1440;
        }

        /** "HH:MM" 解析为当日分钟数 (timeperiod 专用: 允许 24:00=1440=当天结束); 缺省/非法 → def。 */
        int parsePeriodTime(String t, int def) {
            if (t == null || t.trim().isEmpty()) return def;
            try {
                String[] p = t.trim().split(":");
                int h = Integer.parseInt(p[0].trim());
                int m = p.length > 1 ? Integer.parseInt(p[1].trim()) : 0;
                if (h == 24 && m == 0) return 1440;
                if (h < 0 || h > 23 || m < 0 || m > 59) return def;
                return h * 60 + m;
            } catch (Exception e) {
                return def;
            }
        }

        /** 开局广播 (ClientCommands 在玩家点"开始"后 fire 该事件), 发给整房间; 受 enter/chatfix 影响 */
        @EventListenerHandler
        public void onGameStart(ServerGameStartEvent event) {
            if (!config.start.enabled) {
                return;
            }
            try {
                ServerRoom room = safeRoom(event.getGameModule());
                if (room == null) {
                    return;
                }
                broadcast(room, currentLines(config.start));
            } catch (Throwable t) {
                Log.error(TAG + "发送开局广播失败", t);
            }
        }
    }

    private void sendTo(PlayerHess player, String msg) {
        try {
            player.sendSystemMessage(msg);
        } catch (Exception ignored) {
            // 连接已断开等: 静默跳过
        }
    }

    // ==================== 定时器核心 (timed 定点广播 + hourly 整点报时) ====================

    /** 按当前 config.timecheck 重挂周期任务; 已触发记录(lastHourlyFired/lastTimedFired)保留, 防重载重发。
     *
     * 首个 tick 的延迟按当前当天秒数运算 (firstTickDelay), 使此后每个 tick 恰落在
     * "当天秒数 % timecheck == 0" 的网格上 (对齐午夜 0:00). 定点时刻的延迟 = (timecheck - 定点秒数 % timecheck) % timecheck,
     * 定点最大延迟 = timecheck - gcd(timecheck, 60); timecheck=60 时所有定点延迟为 0 (见 README "timecheck" 一节). */
    private void restartTimer() {
        stopTimer();
        int sec = clampTimecheck(config.timecheck);
        int firstDelay = firstTickDelay(sec);
        ScheduledExecutorService s = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "amazinglobby(timer)");
            t.setDaemon(true);
            return t;
        });
        s.scheduleAtFixedRate(this::timerTick, firstDelay, sec, TimeUnit.SECONDS);
        timer = s;
        Log.debug(TAG + "定时器已启动, 周期 " + sec + "s, 首检 " + firstDelay + "s 后 (tick 网格对齐 timecheck 的整倍数)");
    }

    /** 首个 tick 延迟: 取到下一个 "当天秒数 % sec == 0" 时刻的秒数 (0 表示现在就 tick).
     * 之后按固定周期 sec 跑, 网格即 "sec 的整倍数" (对齐 0:00), 定点延迟 = (sec - 定点秒数 % sec) % sec. */
    static int firstTickDelay(int sec) {
        int r = LocalDateTime.now().toLocalTime().toSecondOfDay() % sec;
        return r == 0 ? 0 : sec - r;
    }

    private void stopTimer() {
        if (timer != null && !timer.isShutdown()) {
            timer.shutdownNow();
            timer = null;
        }
    }

    /** timecheck 落在合理区间 (1~3600s), 越界/非法回 60。 */
    private static int clampTimecheck(int v) {
        return (v < 1 || v > 3600) ? 60 : v;
    }

    /** interval 周期(分钟) 落在合理区间 (1~600), 越界/非法回 15。 */
    private static int clampIntervalMinutes(int v) {
        return (v < 1 || v > 600) ? 15 : v;
    }

    /** "HH:MM" 解析为分钟数; 非法/缺省视为 0 (排最前, 0:00 兜底)。外层类静态, 供定时器与进服时段共用。 */
    static int parseMinutes(String t) {
        if (t == null) return 0;
        try {
            String[] p = t.trim().split(":");
            int h = Integer.parseInt(p[0].trim());
            int m = p.length > 1 ? Integer.parseInt(p[1].trim()) : 0;
            if (h < 0 || h > 23 || m < 0 || m > 59) return 0;
            return h * 60 + m;
        } catch (Exception e) {
            return 0;
        }
    }

    /** 每个 timecheck 周期跑一次: 触发 hourly 整点 + timed 定点 + interval 周期 (惰性取房间, 无房间则跳过并保留记录)。 */
    private void timerTick() {
        try {
            LobbyConfig c = this.config;   // 读当前内存配置快照
            if (!c.hourly.enabled && !c.timed.enabled && !c.interval.enabled) return;
            ServerRoom room = safeRoom();
            if (room == null || room.getPlayerManage().playerGroup.isEmpty()) {
                return;   // 服务端此刻不在线/无玩家: 不补发, 记录保持, 下周期再试
            }
            LocalDateTime now = LocalDateTime.now();
            LocalTime nowT = now.toLocalTime();
            int nowSecOfDay = nowT.getHour() * 3600 + nowT.getMinute() * 60 + nowT.getSecond();
            int interval = clampTimecheck(c.timecheck);   // 触发宽限窗, 秒

            // hourly: 只在刚过整点的宽限窗 (前 interval 秒) 内报一次, 同小时不重发;
            // 过了窗 (含服务中途启动) 不再补报, 留待下一个整点. 报时文案的 {time} 等锚定到整点.
            // 定点时刻对齐 timecheck 网格后 (首检延迟见 restartTimer), 每个定点的最大延迟
            // = timecheck - gcd(timecheck, 60); timecheck=60 时恒为 0, 每个整点恰好准点触发.
            if (c.hourly.enabled) {
                LocalDateTime hourStamp = now.withMinute(0).withSecond(0).withNano(0);
                if (nowSecOfDay % 3600 <= interval && !hourStamp.equals(lastHourlyFired.get())) {
                    List<String> lines = c.hourly.message;
                    if (lines != null && !lines.isEmpty()) {
                        broadcast(room, lines, hourStamp.toLocalTime());
                        Log.debug(TAG + "整点报时已发送: " + hourStamp.toLocalTime());
                    }
                    lastHourlyFired.set(hourStamp);   // 空文案也标记, 免本小时每周期白判
                }
            }

            // timed: 每个具名条目, 到达该时刻后、不超过一个检查周期(宽限)内, 且该条目今天未发过
            if (c.timed.enabled && !c.timed.entries.isEmpty()) {
                LocalDate today = now.toLocalDate();
                for (Map.Entry<String, LobbyConfig.TimedEntry> en : c.timed.entries.entrySet()) {
                    LobbyConfig.TimedEntry e = en.getValue();
                    int target = parseMinutes(e.time);
                    if (target < 0) continue;              // 非法时刻: 跳过
                    int targetSecOfDay = target * 60;      // 目标时刻的当日秒数 (分钟精度)
                    int deltaSec = nowSecOfDay - targetSecOfDay;   // ≥0=已到达, 可能为负(未到)
                    boolean inWindow = deltaSec >= 0 && deltaSec <= interval;
                    if (inWindow && !today.equals(lastTimedFired.get(en.getKey()))) {
                        List<String> lines = e.message;
                        if (lines != null && !lines.isEmpty()) {
                            broadcast(room, lines);
                            Log.debug(TAG + "定点广播已发送: " + e.time + " (" + en.getKey() + ")");
                        }
                        lastTimedFired.put(en.getKey(), today);   // 标记当天已发, 防同日重发
                    }
                }
            }

            // interval: 每 minutes 分钟一轮 (对齐 0:00 起, 如 15 → 0:00/0:15/0:30/0:45...),
            // 轮边界后一个宽限窗内发一条; 具名条目按序轮流 (发完回第一个), 每轮发该条目的全部 message 行. 同轮不重发.
            if (c.interval.enabled && !c.interval.entries.isEmpty()) {
                int stepSec = clampIntervalMinutes(c.interval.minutes) * 60;
                int slot = nowSecOfDay / stepSec;                 // 当天第几轮
                int deltaSec = nowSecOfDay - slot * stepSec;      // 距本轮起点的秒数
                if (deltaSec <= interval && slot != lastIntervalSlot.get()) {
                    List<LobbyConfig.TimedEntry> list = new ArrayList<>(c.interval.entries.values());
                    int idx = intervalCursor.getAndIncrement() % list.size();
                    String name = new ArrayList<>(c.interval.entries.keySet()).get(idx);
                    broadcast(room, list.get(idx).message);
                    lastIntervalSlot.set(slot);
                    Log.debug(TAG + "周期广播已发送: 第" + (slot + 1) + "轮 " + (idx + 1) + "/" + list.size() + " (" + name + ")");
                }
            }
        } catch (Throwable t) {
            Log.error(TAG + "定时器执行异常", t);
        }
    }

    /** 惰性取当前房间 (无房间/未初始化返回 null, 不抛异常)。 */
    private ServerRoom safeRoom() {
        try {
            return net.rwhps.server.game.manage.HeadlessModuleManage.INSTANCE.getHps().getRoom();
        } catch (Exception e) {
            return null;
        }
    }

    /** 给整房间广播一组行 (占位符解析 + enter/chatfix 规则同 emitLines, 但发给全房间)。 */
    private void broadcast(ServerRoom room, List<String> raw) {
        broadcast(room, raw, null);
    }

    /** 与上行相同, 但 {time}/{twelvetime} 以 anchor 时刻解析 (anchor=null 用当前时刻)。 */
    private void broadcast(ServerRoom room, List<String> raw, LocalTime anchor) {
        List<String> msgs = new ArrayList<>();
        for (String r : raw) {
            String m = resolvePlaceholders(r, null, room, anchor);
            if (!m.isEmpty()) msgs.add(m);
        }
        if (msgs.isEmpty()) return;
        if (config.enter) {
            // 合并成一条: 用平台真实换行符 (Windows=\r\n, Linux/Mac=\n) 分隔。
            // 框架 sendSystemMessage 经 writeUTF 原样透传字符串, 客户端按真换行渲染,
            // 字面量反斜杠+n (\n 两字符) 客户端不认故不换行 —— 与 RW-HPS 自带 .help 多行消息同款。
            room.getCall().sendSystemMessage(String.join(System.lineSeparator(), msgs));
            return;
        }
        if (config.chatfix) {
            for (int i = msgs.size() - 1; i >= 0; i--) {
                room.getCall().sendSystemMessage(msgs.get(i));
                if (i > 0) sleepQuiet();
            }
        } else {
            for (int i = 0; i < msgs.size(); i++) {
                room.getCall().sendSystemMessage(msgs.get(i));
                if (i < msgs.size() - 1) sleepQuiet();
            }
        }
    }

    /** 逐条发送时的固定间隔 (ms): 客户端按到达时刻给同批消息堆叠排序, 拉开间隔使阅读顺序稳定. 写死 100ms, 不开配置项. */
    private static final int SEND_GAP_MS = 100;

    private static void sleepQuiet() {
        try {
            Thread.sleep(SEND_GAP_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 把一组横幅行发给某玩家: 逐行解析占位符 → 过滤空行 → 依 enter/chatfix 决定发送方式。
     *  - enter=true: 多行用平台真实换行符 (\r\n / \n) 合并成一条发送, 客户端原生换行;
     *  - enter=false: 逐条发送, 相邻两条固定间隔 SEND_GAP_MS 毫秒 (客户端按到达时刻堆叠, 拉开间隔使顺序稳定):
     *      chatfix=true: 按倒序发送 | chatfix=false: 按配置顺序发送;
     */
    private void emitLines(PlayerHess player, List<String> raw, ServerRoom room) {
        if (raw == null || raw.isEmpty()) return;
        List<String> msgs = new ArrayList<>();
        for (String r : raw) {
            String m = resolvePlaceholders(r, player, room);
            if (!m.isEmpty()) msgs.add(m);
        }
        if (msgs.isEmpty()) return;
        if (config.enter) {
            sendTo(player, String.join(System.lineSeparator(), msgs));   // 平台真实换行符, 客户端原生换行
            return;
        }
        if (config.chatfix) {
            for (int i = msgs.size() - 1; i >= 0; i--) {
                sendTo(player, msgs.get(i));   // 倒序
                if (i > 0) sleepQuiet();
            }
        } else {
            for (int i = 0; i < msgs.size(); i++) {
                sendTo(player, msgs.get(i));
                if (i < msgs.size() - 1) sleepQuiet();
            }
        }
    }

    /** 时刻 24 时制 "HH:mm" */
    private static String now24(LocalTime t) {
        return String.format("%02d:%02d", t.getHour(), t.getMinute());
    }

    /** 时刻 12 时制 "h:mm" + ampm 自定义词 (前=上午/AM, 后=下午/PM; 空则不带)。实例方法以便读 config.ampm。 */
    private String now12(LocalTime t) {
        int h = t.getHour() % 12;
        if (h == 0) h = 12;
        boolean pm = t.getHour() >= 12;
        String base = h + ":" + String.format("%02d", t.getMinute());
        String ampm = config.ampm == null ? "" : config.ampm;
        if (ampm.isEmpty()) return base;
        String suffix = ampm.contains("/") ? ampm.split("/", 2)[pm ? 1 : 0] : ampm;
        return base + " " + suffix;
    }

    private String resolvePlaceholders(String line, PlayerHess player, ServerRoom room) {
        return resolvePlaceholders(line, player, room, null);
    }

    /** 与上行相同, 但 {time}/{twelvetime} 以 anchor 时刻解析 (anchor=null 用当前时刻)。报时等需要"整点"文案时用。 */
    private String resolvePlaceholders(String line, PlayerHess player, ServerRoom room, LocalTime anchor) {
        if (line == null || line.isEmpty()) {
            return "";
        }
        LocalTime t = anchor != null ? anchor : LocalTime.now();
        String s = line;
        s = s.replace("{player}", safeName(player));
        s = s.replace("{online}", String.valueOf(onlineCount(room)));
        s = s.replace("{max}", String.valueOf(safeMax()));
        s = s.replace("{map}", safeMap(room));
        s = s.replace("{serverName}", safeServerName());
        s = s.replace("{time}", now24(t));
        s = s.replace("{twelvetime}", now12(t));
        return s;
    }

    private static String safeName(PlayerHess player) {
        if (player == null) {
            return "-";
        }
        try {
            String n = player.getName();
            return n == null ? "-" : n;
        } catch (Exception e) {
            return "-";
        }
    }

    private static int onlineCount(ServerRoom room) {
        try {
            if (room != null) {
                return room.getPlayerManage().playerGroup.size();
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    private static int safeMax() {
        try {
            return Data.configServer.getMaxPlayer();
        } catch (Exception e) {
            return -1;
        }
    }

    private static String safeMap(ServerRoom room) {
        try {
            if (room != null) {
                String m = room.getMaps().getMapName();
                if (m != null) {
                    return m;
                }
            }
        } catch (Exception ignored) {
        }
        return "-";
    }

    private static String safeServerName() {
        try {
            String n = Data.config.getServerName();
            return n == null ? "-" : n;
        } catch (Exception e) {
            return "-";
        }
    }

    private static ServerRoom safeRoom(net.rwhps.server.game.headless.core.AbstractGameModule module) {
        try {
            return module == null ? null : module.getRoom();
        } catch (Exception e) {
            return null;
        }
    }
}

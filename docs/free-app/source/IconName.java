package o;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 按应用名称匹配在线图标库中的已适配图标。
 * 1) 包名直接命中由原逻辑负责；
 * 2) 包名未命中时，用应用名称做归一化后精确匹配（同名/同系列系统应用、渠道服游戏）；
 * 3) 名称不一致时给出关联度高的图标，排在候选样式前面供用户选择。
 */
public final class IconName {
    private static final Pattern BRACKETS = Pattern.compile("\\([^)]*\\)|（[^）]*）|\\[[^\\]]*\\]|【[^】]*】");
    private static final Pattern PUNCT = Pattern.compile("[\\s\\-_·.,，。、:：;；!！?？'\"“”‘’/\\\\|~`@#￥$%^&*+=<>《》〈〉]+");
    private static final String[] BRAND_PREFIX = {
            "vivo", "oppo", "heytap", "coloros", "originos", "iqoo", "realme", "oneplus", "oplus",
            "miui", "xiaomi", "redmi", "huawei", "honor", "harmonyos", "emui", "flyme", "meizu",
            "samsung", "lenovo", "google", "android", "smartisan",
            "锤子", "小米", "红米", "华为", "荣耀", "魅族", "三星", "联想", "一加", "真我",
            "中兴", "努比亚", "酷派", "乐视", "摩托罗拉"
    };
    private static final String[] SUFFIX_TOKENS = {
            "客户端", "手机版", "平板版", "官方版", "最新版", "正式版", "测试版", "体验版",
            "体验服", "测试服", "先锋服", "渠道服", "国际服", "国服", "台服", "港服",
            "华为版", "小米版", "红米版", "oppo版", "vivo版", "一加版", "荣耀版",
            "应用宝版", "微信版", "qq版", "九游版", "4399版", "taptap版", "bilibili版",
            "哔哩哔哩版", "哔哩版", "uc版", "魅族版", "三星版", "极速版", "青春版",
            "精简版", "标准版", "免费版", "完整版", "新版", "旧版", "hd版", "pro版",
            "hd", "pro", "lite", "app", "版", "官方"
    };

    private static final Map<String, String> ALIASES = new HashMap<String, String>();
    static {
        // 各家系统应用的不同叫法 -> 在线图库系统图标 sourceId
        ALIASES.put("原子笔记", "notes");
        ALIASES.put("便签", "notes");
        ALIASES.put("笔记", "notes");
        ALIASES.put("备忘录", "notes");
        ALIASES.put("记事本", "notes");
        ALIASES.put("系统设置", "settings");
        ALIASES.put("相册", "gallery");
        ALIASES.put("图库", "gallery");
        ALIASES.put("照片", "gallery");
        ALIASES.put("时钟", "clock");
        ALIASES.put("闹钟", "clock");
        ALIASES.put("文件管理", "file_manager");
        ALIASES.put("文件管理器", "file_manager");
        ALIASES.put("文件", "file_manager");
        ALIASES.put("录音机", "recorder");
        ALIASES.put("录音", "recorder");
        ALIASES.put("短信", "messages");
        ALIASES.put("信息", "messages");
        ALIASES.put("邮箱", "mail");
        ALIASES.put("电子邮件", "mail");
        ALIASES.put("应用商店", "market");
        ALIASES.put("应用市场", "market");
        ALIASES.put("软件商店", "market");
        ALIASES.put("应用中心", "market");
        ALIASES.put("手机应用商店", "market");
        ALIASES.put("浏览器", "browser");
        ALIASES.put("游戏中心", "game_center");
        ALIASES.put("游戏空间", "game_center");
        ALIASES.put("拨号", "phone");
        ALIASES.put("电话", "phone");
        ALIASES.put("联系人", "phone");
        ALIASES.put("通讯录", "phone");
    }

    private static final Map<String, String> LABEL_CACHE = new HashMap<String, String>();
    private static final Map<String, List<wj>> EXACT_CACHE = new HashMap<String, List<wj>>();
    private static final Map<String, List<wj>> RELATED_CACHE = new HashMap<String, List<wj>>();
    private static volatile String cacheRevision = "";

    // 预计算索引：避免每扫描一个应用都对整个目录做归一化和相似度计算
    private static final class Profile {
        final wj w;
        final String norm;
        final Set<String> bigrams;
        final Set<Character> chars;
        Profile(wj w, String norm) {
            this.w = w;
            this.norm = norm;
            this.bigrams = bigrams(norm);
            this.chars = chars(norm);
        }
    }

    private static final Map<String, Profile> PROFILES = new HashMap<String, Profile>();
    private static final Map<String, List<wj>> EXACT_INDEX = new HashMap<String, List<wj>>();
    private static final Map<String, List<Integer>> BIGRAM_INDEX = new HashMap<String, List<Integer>>();
    private static final Map<Character, List<Integer>> CHAR_INDEX = new HashMap<Character, List<Integer>>();
    private static final List<Profile> PROFILE_LIST = new ArrayList<Profile>();

    private IconName() {}

    public static v60 enhance(v60 base, uj cat, String pkg, String label) {
        if (cat == null) return base;
        wj matched = null;
        List<wj> list = new ArrayList<wj>();
        if (base != null) {
            if (base.i instanceof wj) matched = (wj) base.i;
            if (base.j instanceof List) {
                for (Object o : (List) base.j) {
                    if (o instanceof wj) addUnique(list, (wj) o);
                }
            }
            if (matched != null && !containsSource(list, matched.a)) {
                list.add(0, matched);
            }
        }
        if (matched == null && list.isEmpty()) {
            String lab = (label != null && label.trim().length() > 0) ? label : IconPick.labelOf(pkg);
            if (lab != null && lab.trim().length() > 0) {
                List<wj> exact = exactMatches(cat, lab);
                if (!exact.isEmpty()) {
                    matched = pickBest(exact);
                    for (wj w : exact) addUnique(list, w);
                }
                List<wj> rel = relatedMatches(cat, lab);
                for (wj w : rel) addUnique(list, w);
            }
        }
        return new v60(matched, list);
    }

    /** 供 uj.a(package) 空结果时回退使用：仅返回同名精确匹配，避免误配。 */
    public static List<wj> fallbackList(uj cat, String pkg) {
        if (cat == null || pkg == null) return Collections.emptyList();
        String lab = IconPick.labelOf(pkg);
        if (lab == null || lab.trim().length() == 0) return Collections.emptyList();
        return exactMatches(cat, lab);
    }

    /** 相关图标（用于候选样式列表） */
    public static List<wj> relatedList(uj cat, String pkg, String label) {
        if (cat == null) return Collections.emptyList();
        String lab = (label != null && label.trim().length() > 0) ? label : IconPick.labelOf(pkg);
        if (lab == null || lab.trim().length() == 0) return Collections.emptyList();
        return relatedMatches(cat, lab);
    }

    private static synchronized void checkRevision(uj cat) {
        String rev = cat != null ? String.valueOf(cat.a) : "";
        if (!rev.equals(cacheRevision)) {
            cacheRevision = rev;
            EXACT_CACHE.clear();
            RELATED_CACHE.clear();
            LABEL_CACHE.clear();
            PROFILES.clear();
            EXACT_INDEX.clear();
            BIGRAM_INDEX.clear();
            CHAR_INDEX.clear();
            PROFILE_LIST.clear();
        }
    }

    private static synchronized void ensureIndex(uj cat) {
        checkRevision(cat);
        if (!PROFILE_LIST.isEmpty() || cat == null || cat.i == null) return;
        int idx = 0;
        for (Object o : cat.i) {
            if (!(o instanceof wj)) continue;
            wj w = (wj) o;
            if (w == null) continue;
            String key = w.a != null ? w.a : ("#" + idx);
            String nm = norm(w.b);
            Profile p = new Profile(w, nm);
            PROFILES.put(key, p);
            PROFILE_LIST.add(p);
            int pi = PROFILE_LIST.size() - 1;
            if (nm.length() > 0) {
                addExactIndex(nm, w);
                for (String bg : p.bigrams) indexAdd(BIGRAM_INDEX, bg, pi);
                for (Character ch : p.chars) indexAdd(CHAR_INDEX, ch, pi);
            }
            // 别名也作为精确名称与相似度候选（仅精确索引，保持原逻辑的精确匹配范围）
            if (w.f != null && w.f.length() > 0) {
                String[] parts = w.f.split("[\\s,，、|/]+");
                for (String part : parts) {
                    String n2 = norm(part);
                    if (n2.length() > 0) addExactIndex(n2, w);
                }
            }
            idx++;
        }
    }

    private static void addExactIndex(String key, wj w) {
        if (key == null || key.length() == 0) return;
        List<wj> l = EXACT_INDEX.get(key);
        if (l == null) { l = new ArrayList<wj>(); EXACT_INDEX.put(key, l); }
        if (!containsSource(l, w.a)) l.add(w);
    }

    private static <T> void indexAdd(Map<T, List<Integer>> map, T key, int idx) {
        List<Integer> l = map.get(key);
        if (l == null) { l = new ArrayList<Integer>(); map.put(key, l); }
        l.add(Integer.valueOf(idx));
    }

    private static List<wj> exactMatches(uj cat, String label) {
        ensureIndex(cat);
        String key = norm(label);
        if (key.length() == 0) return Collections.emptyList();
        List<wj> hit = EXACT_CACHE.get(key);
        if (hit != null) return hit;
        List<wj> out = new ArrayList<wj>();
        List<wj> indexed = EXACT_INDEX.get(key);
        if (indexed != null) {
            for (wj w : indexed) addUnique(out, w);
        }
        // 语义别名（如 vivo 原子笔记 -> 便签图标）
        String alias = ALIASES.get(key);
        if (alias != null) {
            Object a = cat.k.get(alias);
            if (a instanceof wj) addUnique(out, (wj) a);
        }
        sortBest(out);
        EXACT_CACHE.put(key, out);
        return out;
    }

    private static List<wj> relatedMatches(uj cat, String label) {
        ensureIndex(cat);
        String key = norm(label);
        if (key.length() < 2) return Collections.emptyList();
        List<wj> hit = RELATED_CACHE.get(key);
        if (hit != null) return hit;
        Profile q = new Profile(null, key);
        HashSet<Integer> cand = new HashSet<Integer>();
        for (String bg : q.bigrams) {
            List<Integer> l = BIGRAM_INDEX.get(bg);
            if (l != null) cand.addAll(l);
        }
        // 仅当二字索引完全没命中时才退回单字索引，避免常见字把候选集撑得过大
        if (cand.isEmpty()) {
            for (Character ch : q.chars) {
                List<Integer> l = CHAR_INDEX.get(ch);
                if (l != null) cand.addAll(l);
            }
        }
        ArrayList<Profile> parsed = new ArrayList<Profile>();
        ArrayList<Integer> scores = new ArrayList<Integer>();
        for (Integer ii : cand) {
            int i = ii.intValue();
            if (i < 0 || i >= PROFILE_LIST.size()) continue;
            Profile p = PROFILE_LIST.get(i);
            if (p.norm.length() == 0) continue;
            int sc = similarity(q, p);
            if (sc >= 110) {
                parsed.add(p);
                scores.add(Integer.valueOf(sc));
            }
        }
        Integer[] order = new Integer[parsed.size()];
        for (int i = 0; i < order.length; i++) order[i] = Integer.valueOf(i);
        final List<Profile> fParsed = parsed;
        final List<Integer> fScores = scores;
        java.util.Arrays.sort(order, new Comparator<Integer>() {
            @Override public int compare(Integer a, Integer b) {
                int c = fScores.get(b).intValue() - fScores.get(a).intValue();
                if (c != 0) return c;
                boolean oa = fParsed.get(a).w.e();
                boolean ob = fParsed.get(b).w.e();
                if (oa != ob) return oa ? -1 : 1;
                return a.intValue() - b.intValue();
            }
        });
        List<wj> out = new ArrayList<wj>();
        Set<String> seen = new HashSet<String>();
        for (int i = 0; i < order.length && out.size() < 8; i++) {
            wj w = fParsed.get(order[i].intValue()).w;
            if (w == null || w.a == null) continue;
            if (seen.add(w.a)) out.add(w);
        }
        RELATED_CACHE.put(key, out);
        return out;
    }

    private static void sortBest(List<wj> list) {
        Collections.sort(list, new Comparator<wj>() {
            @Override public int compare(wj a, wj b) {
                boolean ao = a.e();
                boolean bo = b.e();
                if (ao != bo) return ao ? -1 : 1;
                boolean ap = a.k != null && a.k.booleanValue();
                boolean bp = b.k != null && b.k.booleanValue();
                if (ap != bp) return ap ? -1 : 1;
                String ai = a.a != null ? a.a : "";
                String bi = b.a != null ? b.a : "";
                return ai.compareTo(bi);
            }
        });
    }

    private static wj pickBest(List<wj> list) {
        if (list == null || list.isEmpty()) return null;
        wj best = list.get(0);
        for (wj w : list) {
            boolean be = best.e();
            boolean we = w.e();
            if (we && !be) { best = w; break; }
        }
        return best;
    }

    private static int similarity(Profile a, Profile b) {
        if (a.norm.equals(b.norm)) return 1000;
        int minLen = Math.min(a.norm.length(), b.norm.length());
        if (minLen >= 2) {
            if (a.norm.length() > b.norm.length() && a.norm.contains(b.norm)) {
                return 640 + 200 * b.norm.length() / a.norm.length();
            }
            if (b.norm.length() > a.norm.length() && b.norm.contains(a.norm)) {
                return 620 + 200 * a.norm.length() / b.norm.length();
            }
        }
        int inter = 0;
        Set<String> ba = a.bigrams;
        Set<String> bb = b.bigrams;
        if (ba.size() > bb.size()) { Set<String> t = ba; ba = bb; bb = t; }
        for (String s : ba) if (bb.contains(s)) inter++;
        int union = a.bigrams.size() + b.bigrams.size() - inter;
        double dice = union > 0 ? (2.0 * inter / union) : 0.0;
        int ci = 0;
        Set<Character> ca = a.chars;
        Set<Character> cb = b.chars;
        if (ca.size() > cb.size()) { Set<Character> t = ca; ca = cb; cb = t; }
        for (Character c : ca) if (cb.contains(c)) ci++;
        int cu = a.chars.size() + b.chars.size() - ci;
        double jac = cu > 0 ? ((double) ci / cu) : 0.0;
        int score = (int) Math.round((dice * 0.7 + jac * 0.3) * 420.0);
        if (score < 110 && ci >= 2 && ci >= Math.min(a.chars.size(), b.chars.size()) * 0.5) {
            score = 110 + (int) Math.round(jac * 60.0);
        }
        return score;
    }

    private static Set<String> bigrams(String s) {
        Set<String> set = new HashSet<String>();
        if (s.length() == 1) { set.add(s); return set; }
        for (int i = 0; i + 1 < s.length(); i++) set.add(s.substring(i, i + 2));
        return set;
    }

    private static Set<Character> chars(String s) {
        Set<Character> set = new HashSet<Character>();
        for (int i = 0; i < s.length(); i++) set.add(Character.valueOf(s.charAt(i)));
        return set;
    }

    /** 应用名/图标名归一化：去括号、渠道后缀、品牌前缀、标点空白。 */
    public static String norm(String raw) {
        if (raw == null) return "";
        String s = raw.trim().toLowerCase(Locale.ROOT);
        Matcher m = BRACKETS.matcher(s);
        s = m.replaceAll("");
        s = PUNCT.matcher(s).replaceAll("");
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String pre : BRAND_PREFIX) {
                if (s.length() > pre.length() && s.startsWith(pre)) {
                    s = s.substring(pre.length());
                    changed = true;
                    break;
                }
            }
        }
        changed = true;
        while (changed) {
            changed = false;
            for (String suf : SUFFIX_TOKENS) {
                if (s.length() > suf.length() && s.endsWith(suf)) {
                    s = s.substring(0, s.length() - suf.length());
                    changed = true;
                    break;
                }
                // 英文后缀允许整词相等时也不清空
            }
        }
        return s;
    }

    private static boolean containsSource(List<wj> list, String id) {
        if (id == null) return false;
        for (wj w : list) if (w != null && w.a != null && w.a.equals(id)) return true;
        return false;
    }

    private static void addUnique(List<wj> list, wj w) {
        if (w == null) return;
        if (!containsSource(list, w.a)) list.add(w);
    }
}

package ru.pandemonium.home;

final class Layout {
    static final int SECOND=13, INSIDE=25;
    static final int[] FOLDER_ICONS={15,18,19};
    static final int[] START={25,49,85};
    static final int[] PAGES={2,3,4};
    static final String[] KEYS={
        "video", "happ", "market", "mirpay", "play", "security", "rustore", "google", "phone", "firefox", "messages", "camera", "telegram",
        "mymagnit", "gazprom", "folder_catalog", "maps", "tbank", "folder_tools", "folder_faves", "gallery", "lawnchair", "bell", "eye", "-",
        "lords", "pinterest", "ai", "ibis", "express", "photoshop", "genshin", "chatgpt", "hide", "myoppo", "teams", "deepseek",
        "claude", "github", "vector", "qwen", "happy", "capcut", "kimi", "steam", "grok", "fdroid", "heli", "-",
        "docs", "calendar", "weather", "files", "notes", "studio", "recorder", "compass", "calculator", "clone", "lockscreen", "contacts",
        "alarm", "beeline", "translate", "saby", "yabrowser", "photomath", "author", "geogebra", "culture", "deepl", "yasno", "tpay",
        "yandex", "liberio", "operagx", "tag", "vector", "tor", "-", "-", "-", "-", "-", "-",
        "themes", "music", "party", "ozon", "games", "web", "settings", "yamarket", "magnit", "tax", "yago", "ozonbank",
        "hh", "pinterest", "twitch", "wb", "vkmessenger", "alfa", "halva", "dodo", "gos", "tiktok", "duck", "yago",
        "sbpay", "five", "expiry", "vk", "goskey", "ttplugin", "dina", "postbank", "select", "invest", "whatsapp", "kari",
        "twitch", "bank", "introvert", "ping", "antistress", "milano", "maxchat", "ficbook", "-", "-", "-", "instagram",
    };
    static int group(int id){
        for(int i=0;i<FOLDER_ICONS.length;i++) if(id==FOLDER_ICONS[i])return i;
        return -1;
    }
}

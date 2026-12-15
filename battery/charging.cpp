#include <chrono>
#include <cstring>
#include <ctime>
#include <dirent.h>
#include <fstream>
#include <string>
#include <thread>
#include <android/log.h>
#include <sys/system_properties.h>

#define TAG "charging"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

#define T_NODE "/sys/class/power_supply/battery/temp"
#define C_NODE "/sys/class/power_supply/battery/capacity"
#define S_NODE "/sys/class/power_supply/battery/status"
#define L_NODE "/sys/class/power_supply/battery/charge_control_limit"
#define NIGHT_NODE "/sys/class/qcom-battery/night_charging"
#define BRIGHTNESS_NODE "/sys/class/backlight/panel0-backlight/brightness"

#define PROP_SMART "persist.sys.garnet.charging.smart"
#define PROP_EMERGENCY "persist.sys.garnet.charging.emergency"
#define PROP_HEAVY "persist.sys.garnet.charging.heavy_load"
#define PROP_NIGHT "persist.sys.garnet.charging.night"

#define HYST 10             // 1.0C cooling hysteresis per step
#define GUARD_ON 430        // 43.0C Thermal Guard trigger
#define GUARD_OFF 415       // 41.5C Thermal Guard release
#define EMERG_CAP_ON 15     // <= 15% enter Emergency
#define EMERG_CAP_OFF 25    // >= 25% exit Emergency
#define EMERG_TEMP_MAX 415  // 41.5C max temp for Emergency
#define SKIN_HEAVY_ON 45000  // 45.0C quiet_therm (~40.5C batt) enter Heavy Load
#define SKIN_HEAVY_OFF 42500 // 42.5C quiet_therm (~38.0C batt) exit Heavy Load

enum State {
    STATE_NORMAL = 0,
    STATE_OFF,
    STATE_EMERGENCY,
    STATE_HEAVY,
    STATE_GUARD,
};

static const char* state_name(State s) {
    switch (s) {
        case STATE_GUARD:     return "GUARD";
        case STATE_HEAVY:     return "HEAVY";
        case STATE_EMERGENCY: return "EMERGENCY";
        case STATE_OFF:       return "OFF";
        default:              return "NORMAL";
    }
}

static bool read_int(const char* path, int& v) {
    std::ifstream f(path);
    return static_cast<bool>(f >> v);
}

static bool read_str(const char* path, std::string& s) {
    std::ifstream f(path);
    return static_cast<bool>(f >> s);
}

static bool write_int(const char* path, int v) {
    std::ofstream f(path);
    if (!f.is_open()) return false;
    f << v;
    f.flush();
    return f.good();
}

static bool get_prop_bool(const char* key, bool def_val) {
    char val[PROP_VALUE_MAX] = {};
    if (__system_property_get(key, val) <= 0) return def_val;
    return std::strcmp(val, "1") == 0 || std::strcmp(val, "true") == 0;
}

static std::string find_quiet_therm_node() {
    DIR* dir = opendir("/sys/class/thermal");
    if (!dir) return "";
    struct dirent* ent;
    std::string result;
    while ((ent = readdir(dir)) != nullptr) {
        if (std::strncmp(ent->d_name, "thermal_zone", 12) != 0) continue;
        std::string base = std::string("/sys/class/thermal/") + ent->d_name;
        std::string type;
        if (read_str((base + "/type").c_str(), type) && type == "quiet_therm") {
            result = base + "/temp";
            break;
        }
    }
    closedir(dir);
    return result;
}

static bool is_night_window() {
    std::time_t now = std::time(nullptr);
    struct tm lt {};
    if (!localtime_r(&now, &lt)) return false;
    int mins = lt.tm_hour * 60 + lt.tm_min;
    return mins >= (22 * 60) || mins < (5 * 60 + 30);
}

static void sync_night_charging(int want) {
    int cur = -1;
    if (read_int(NIGHT_NODE, cur) && cur == want) return;
    write_int(NIGHT_NODE, want);
}

static int normal_tier(int t) {
    if (t >= 410) return 15;
    if (t >= 390) return 10;
    if (t >= 370) return 5;
    return 0;
}

static int normal_threshold(int idx) {
    switch (idx) {
        case 15: return 410;
        case 10: return 390;
        case 5:  return 370;
        default: return 0;
    }
}

static int heavy_tier(int t) {
    if (t >= 370) return 15;
    if (t >= 350) return 10;
    return 5;
}

static int heavy_threshold(int idx) {
    switch (idx) {
        case 15: return 370;
        case 10: return 350;
        default: return 0;
    }
}

int main() {
    bool thermal_guard = false;
    bool emergency_active = false;
    bool heavy_active = false;
    int normal_want = 0;
    int heavy_want = 5;
    State prev_state = STATE_NORMAL;
    int last_log_key = -1;

    std::string skin_node = find_quiet_therm_node();

    int init_cur = -1;
    if (read_int(L_NODE, init_cur) &&
        (init_cur == 0 || init_cur == 5 ||
         init_cur == 10 || init_cur == 15)) {
        normal_want = init_cur;
    }

    LOGI("smart charging daemon started (skin=%s)",
         skin_node.empty() ? "none" : skin_node.c_str());

    while (true) {
        int t = 0;
        if (!read_int(T_NODE, t)) {
            LOGI("temp read failed");
            std::this_thread::sleep_for(std::chrono::seconds(5));
            continue;
        }
        if (t < 100) t *= 10;

        std::string status;
        bool discharging = read_str(S_NODE, status) &&
                           status.rfind("Discharging", 0) == 0;
        if (discharging) {
            thermal_guard = false;
            emergency_active = false;
            heavy_active = false;
            normal_want = 0;
            heavy_want = 5;
            prev_state = STATE_NORMAL;
            sync_night_charging(0);
            std::this_thread::sleep_for(std::chrono::seconds(5));
            continue;
        }

        bool smart_en = get_prop_bool(PROP_SMART, true);
        bool emerg_en = smart_en && get_prop_bool(PROP_EMERGENCY, true);
        bool heavy_en = smart_en && get_prop_bool(PROP_HEAVY, true);
        bool night_en = smart_en && get_prop_bool(PROP_NIGHT, true);

        int cap = 50;
        read_int(C_NODE, cap);

        int brightness = 0;
        bool screen_on = read_int(BRIGHTNESS_NODE, brightness) && brightness > 0;

        if (skin_node.empty()) skin_node = find_quiet_therm_node();
        int skin_mc = 0;
        bool has_skin = !skin_node.empty() && read_int(skin_node.c_str(), skin_mc);
        if (has_skin && skin_mc > 0 && skin_mc < 1000) skin_mc *= 1000;

        if (!heavy_en || !screen_on || !has_skin) {
            heavy_active = false;
        } else if (!heavy_active && skin_mc >= SKIN_HEAVY_ON) {
            heavy_active = true;
        } else if (heavy_active && skin_mc <= SKIN_HEAVY_OFF) {
            heavy_active = false;
        }

        // Priority 0: Thermal Guard (always active)
        if (!thermal_guard && t >= GUARD_ON) {
            thermal_guard = true;
        } else if (thermal_guard && t <= GUARD_OFF) {
            thermal_guard = false;
        }

        // Priority 2: Emergency Charging
        if (!emerg_en || heavy_active || thermal_guard || t >= EMERG_TEMP_MAX) {
            emergency_active = false;
        } else if (!emergency_active && cap <= EMERG_CAP_ON) {
            emergency_active = true;
        } else if (emergency_active && cap >= EMERG_CAP_OFF) {
            emergency_active = false;
        }

        // Hardware night charging (paused during Emergency)
        int want_night = (night_en && !emergency_active && is_night_window()) ? 1 : 0;
        sync_night_charging(want_night);

        State state;
        int want;

        if (thermal_guard) {
            state = STATE_GUARD;
            want = 15;
        } else if (!smart_en) {
            state = STATE_OFF;
            want = 0;
        } else if (heavy_active) {
            state = STATE_HEAVY;
            int target = heavy_tier(t);
            if (prev_state == STATE_HEAVY &&
                target < heavy_want &&
                t >= heavy_threshold(heavy_want) - HYST) {
                target = heavy_want;
            }
            heavy_want = target;
            want = heavy_want;
        } else if (emergency_active) {
            state = STATE_EMERGENCY;
            want = 0;
        } else {
            state = STATE_NORMAL;
            int target = normal_tier(t);
            if (prev_state == STATE_NORMAL &&
                target < normal_want &&
                t >= normal_threshold(normal_want) - HYST) {
                target = normal_want;
            }
            normal_want = target;
            want = normal_want;
        }

        if (state != prev_state) {
            LOGI("state %s -> %s | batt=%d.%dC skin=%d.%dC cap=%d%% scr=%d night=%d | want=%d",
                 state_name(prev_state), state_name(state),
                 t / 10, t % 10, skin_mc / 1000, (skin_mc % 1000) / 100,
                 cap, screen_on ? 1 : 0, want_night, want);
            prev_state = state;
        }

        int cur = -1;
        read_int(L_NODE, cur);

        if (last_log_key == -1) {
            LOGI("[%s] batt=%d.%dC skin=%d.%dC cap=%d%% night=%d | want %d | now %d",
                 state_name(state), t / 10, t % 10,
                 skin_mc / 1000, (skin_mc % 1000) / 100,
                 cap, want_night, want, cur);
            last_log_key = 0;
        }

        if (cur != want) {
            bool ok = write_int(L_NODE, want);
            int after = -1;
            read_int(L_NODE, after);

            int key = static_cast<int>(state) * 100000 +
                      want * 10000 + (cur + 1) * 100 + (after + 1);
            if (key != last_log_key) {
                LOGI("[%s] batt=%d.%dC skin=%d.%dC cap=%d%% night=%d | want %d | was %d | now %d%s",
                     state_name(state), t / 10, t % 10,
                     skin_mc / 1000, (skin_mc % 1000) / 100,
                     cap, want_night, want, cur, after, ok ? "" : " | write failed");
                last_log_key = key;
            }
        }

        std::this_thread::sleep_for(std::chrono::seconds(5));
    }
    return 0;
}

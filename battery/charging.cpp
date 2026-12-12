#include <chrono>
#include <ctime>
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
#define SCONFIG_NODE "/sys/class/thermal/thermal_message/sconfig"
#define BRIGHTNESS_NODE "/sys/class/backlight/panel0-backlight/brightness"

#define PROP_SMART "persist.sys.garnet.charging.smart"
#define PROP_EMERGENCY "persist.sys.garnet.charging.emergency"
#define PROP_HEAVY "persist.sys.garnet.charging.heavy_load"
#define PROP_NIGHT "persist.sys.garnet.charging.night"

#define HYST 10            // 1.0C cooling hysteresis per step
#define GUARD_ON 430       // 43.0C Thermal Guard trigger
#define GUARD_OFF 415      // 41.5C Thermal Guard exit
#define EMERG_CAP_ON 15    // <= 15% Emergency trigger
#define EMERG_CAP_OFF 25   // >= 25% Emergency exit
#define EMERG_TEMP_MAX 415 // 41.5C Emergency ceiling

enum State {
    STATE_OFF = 0,
    STATE_NORMAL,
    STATE_EMERGENCY,
    STATE_HEAVY,
    STATE_GUARD,
};

static const char* state_name(State s) {
    switch (s) {
        case STATE_GUARD:     return "GUARD";
        case STATE_HEAVY:     return "HEAVY";
        case STATE_EMERGENCY: return "EMERG";
        case STATE_NORMAL:    return "NORMAL";
        default:              return "OFF";
    }
}

static bool get_prop_bool(const char* key, bool def) {
    char val[PROP_VALUE_MAX] = {0};
    if (__system_property_get(key, val) <= 0) return def;
    return val[0] == '1' || val[0] == 't' || val[0] == 'T';
}

static bool read_int(const char* path, int& v) {
    std::ifstream f(path);
    return static_cast<bool>(f >> v);
}

static bool read_str(const char* path, std::string& out) {
    std::ifstream f(path);
    if (!f.is_open()) return false;
    return static_cast<bool>(std::getline(f, out));
}

static bool write_int(const char* path, int v) {
    std::ofstream f(path);
    if (!f.is_open()) return false;
    f << v;
    f.flush();
    return f.good();
}

static bool is_night_window() {
    std::time_t now = std::time(nullptr);
    struct tm lt {};
    if (!localtime_r(&now, &lt)) return false;
    if (lt.tm_year + 1900 < 2024) return false; // skip until RTC synced
    int mins = lt.tm_hour * 60 + lt.tm_min;
    // 22:00 (1320) -> 05:30 (330)
    return mins >= (22 * 60) || mins < (5 * 60 + 30);
}

static void sync_night_charging(int want_night) {
    int cur = -1;
    if (read_int(NIGHT_NODE, cur) && cur == want_night) return;
    bool ok = write_int(NIGHT_NODE, want_night);
    LOGI("night_charging -> %d (was %d)%s",
         want_night, cur, ok ? "" : " | write failed");
}

static bool is_heavy_sconfig(int sc) {
    // ThermalUtils: 9=Gaming, 10=Benchmark, 12=Camera
    return sc == 9 || sc == 10 || sc == 12;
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
    int normal_want = 0;
    int heavy_want = 5;
    State prev_state = STATE_NORMAL;
    int last_log_key = -1;

    int init_cur = -1;
    if (read_int(L_NODE, init_cur) &&
        (init_cur == 0 || init_cur == 5 ||
         init_cur == 10 || init_cur == 15)) {
        normal_want = init_cur;
    }

    LOGI("smart charging daemon started");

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

        int cap = -1;
        read_int(C_NODE, cap);

        int sconfig = 0;
        read_int(SCONFIG_NODE, sconfig);

        int brightness = 0;
        bool screen_on = read_int(BRIGHTNESS_NODE, brightness) && brightness > 0;
        bool heavy_active = heavy_en && screen_on && is_heavy_sconfig(sconfig);

        // Priority 0 (Safety): Thermal Guard is always active
        if (t >= GUARD_ON) {
            thermal_guard = true;
        } else if (t <= GUARD_OFF) {
            thermal_guard = false;
        }

        // Priority 2: Emergency Charging latch
        if (emerg_en && cap >= 0) {
            if (!emergency_active && cap <= EMERG_CAP_ON &&
                !heavy_active && t < EMERG_TEMP_MAX) {
                emergency_active = true;
            } else if (emergency_active &&
                       (cap >= EMERG_CAP_OFF || t >= EMERG_TEMP_MAX)) {
                emergency_active = false;
            }
        } else {
            emergency_active = false;
        }

        // Hardware Night Charging (hold 80% during 22:00-05:30 unless Emergency)
        int want_night = (night_en && !emergency_active && is_night_window()) ? 1 : 0;
        sync_night_charging(want_night);

        State state = STATE_OFF;
        int want = 0;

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
            LOGI("state %s -> %s | %d.%dC cap=%d%% sc=%d scr=%d night=%d | want=%d",
                 state_name(prev_state), state_name(state),
                 t / 10, t % 10, cap, sconfig, screen_on ? 1 : 0, want_night, want);
            prev_state = state;
        }

        int cur = -1;
        read_int(L_NODE, cur);

        if (last_log_key == -1) {
            LOGI("[%s] %d.%dC cap=%d%% night=%d | want %d | now %d",
                 state_name(state), t / 10, t % 10, cap, want_night, want, cur);
            last_log_key = 0;
        }

        if (cur != want) {
            bool ok = write_int(L_NODE, want);
            int after = -1;
            read_int(L_NODE, after);

            int key = static_cast<int>(state) * 100000 +
                      want * 10000 + (cur + 1) * 100 + (after + 1);
            if (key != last_log_key) {
                LOGI("[%s] %d.%dC cap=%d%% night=%d | want %d | was %d | now %d%s",
                     state_name(state), t / 10, t % 10, cap, want_night,
                     want, cur, after, ok ? "" : " | write failed");
                last_log_key = key;
            }
        }

        std::this_thread::sleep_for(std::chrono::seconds(5));
    }
    return 0;
}

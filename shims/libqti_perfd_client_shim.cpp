#include <cstring>
#include <sys/system_properties.h>

extern "C" int perf_get_prop_extn(const char* prop, char* val, size_t len, const char* def) {
    if (!val || len == 0) return -1;
    char buf[PROP_VALUE_MAX] = {0};
    int ret = (prop && prop[0]) ? __system_property_get(prop, buf) : 0;
    const char* src = (ret > 0) ? buf : (def ? def : "");
    std::strncpy(val, src, len - 1);
    val[len - 1] = '\0';
    return 0;
}

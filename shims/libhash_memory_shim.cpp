#include <cstddef>
#include <cstdint>

extern "C" __attribute__((visibility("default")))
size_t _ZNSt3__113__hash_memoryEPKvm(const void* ptr, size_t len) noexcept {
    const uint64_t m = 0xc6a4a7935bd1e995ULL;
    const int r = 47;
    uint64_t h = len ^ (len * m);

    const uint8_t* data = static_cast<const uint8_t*>(ptr);
    const uint8_t* end = data + (len & ~7ULL);

    while (data != end) {
        uint64_t k;
        __builtin_memcpy(&k, data, sizeof(k));
        data += sizeof(k);

        k *= m;
        k ^= k >> r;
        k *= m;

        h ^= k;
        h *= m;
    }

    switch (len & 7) {
        case 7: h ^= static_cast<uint64_t>(data[6]) << 48; [[fallthrough]];
        case 6: h ^= static_cast<uint64_t>(data[5]) << 40; [[fallthrough]];
        case 5: h ^= static_cast<uint64_t>(data[4]) << 32; [[fallthrough]];
        case 4: h ^= static_cast<uint64_t>(data[3]) << 24; [[fallthrough]];
        case 3: h ^= static_cast<uint64_t>(data[2]) << 16; [[fallthrough]];
        case 2: h ^= static_cast<uint64_t>(data[1]) << 8;  [[fallthrough]];
        case 1: h ^= static_cast<uint64_t>(data[0]);
                h *= m;
    }

    h ^= h >> r;
    h *= m;
    h ^= h >> r;
    return static_cast<size_t>(h);
}

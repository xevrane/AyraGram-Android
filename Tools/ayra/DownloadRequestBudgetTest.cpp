#include "../../TMessagesProj/jni/tgnet/DownloadRequestBudget.h"
#include <cassert>
#include <cstdio>

int main() {
    constexpr uint32_t mb = 1024u * 1024;
    static_assert(DownloadRequestBudget::WideWindow == 524288, "Java/native request flags");
    DownloadRequestBudget normal(false);
    assert(normal.acquire(1, false, 2 * mb));
    assert(!normal.acquire(1, false, 1));
    assert(normal.acquire(1, false, 14 * mb, true));
    assert(!normal.acquire(1, false, 1, true));
    assert(normal.acquire(1, false, 0));
    assert(normal.acquire(1, true, 2 * mb, true));
    assert(!normal.acquire(1, true, 1, true));
    assert(normal.acquire(2, false, 2 * mb));
    DownloadRequestBudget resumed(false);
    resumed.account(3, false, 8 * mb);
    assert(!resumed.acquire(3, false, 1));
    assert(resumed.acquire(3, false, 8 * mb, true));
    assert(!resumed.acquire(3, false, 1, true));
    assert(!resumed.acquire(4, false, 16 * mb + 1, true));
    DownloadRequestBudget first(false);
    for (int i = 0; i < 32; ++i) assert(first.acquire(5, false, mb / 2, true));
    assert(!first.acquire(5, false, mb / 2, true));
    DownloadRequestBudget premium(true);
    assert(premium.acquire(6, false, 16 * mb));
    assert(!premium.acquire(6, false, 1));
    std::puts("PASS native scheduling: default, wide, mixed, small, resume, DC isolation, control, premium");
}

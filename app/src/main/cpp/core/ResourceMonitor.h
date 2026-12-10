#pragma once
#include <thread>
#include <atomic>
#include <algorithm>

namespace vibeforge {

    class AdaptiveResourceController {
    public:
        AdaptiveResourceController() {
            unsigned int totalCores = std::thread::hardware_concurrency();
            if (totalCores == 0) totalCores = 8;
            // UI va tizim uchun 2 yadro qoldiramiz, 8GB+ RAM da max 6 parallel trek
            maxAllowedThreads_ = std::clamp(static_cast<int>(totalCores) - 2, 2, 6);
            currentTargetThreads_.store(maxAllowedThreads_);
        }

        void updateSystemState(long availableRamMb, int thermalStatus) {
            int threads = maxAllowedThreads_;

            if (availableRamMb < 1200) {
                threads = 1;
            } else if (availableRamMb < 2500) {
                threads = std::min(threads, 2);
            }

            if (thermalStatus >= 4) {
                threads = 1;
            } else if (thermalStatus == 3) {
                threads = std::max(1, threads / 2);
            }

            currentTargetThreads_.store(threads);
        }

        int getOptimalThreadCount() const noexcept {
            return currentTargetThreads_.load();
        }

    private:
        int maxAllowedThreads_ = 4;
        std::atomic<int> currentTargetThreads_{4};
    };

    using ResourceMonitor = AdaptiveResourceController;

} // namespace vibeforge

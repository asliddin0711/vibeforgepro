#pragma once
#include <vector>
#include <cstdlib>
#include <cstring>
#include <stdexcept>
#include <algorithm>

namespace vibeforge {

// 64-bayt CPU kesh liniyasiga moslashtirilgan 64-bit Double Bufer
    class AlignedDoubleBuffer {
    public:
        explicit AlignedDoubleBuffer(size_t capacity = 0) : capacity_(0), data_(nullptr) {
            if (capacity > 0) resize(capacity);
        }

        ~AlignedDoubleBuffer() {
            release();
        }

        AlignedDoubleBuffer(const AlignedDoubleBuffer&) = delete;
        AlignedDoubleBuffer& operator=(const AlignedDoubleBuffer&) = delete;

        AlignedDoubleBuffer(AlignedDoubleBuffer&& other) noexcept
                : capacity_(other.capacity_), data_(other.data_) {
            other.capacity_ = 0;
            other.data_ = nullptr;
        }

        void resize(size_t newCapacity) {
            if (newCapacity <= capacity_ && data_ != nullptr) {
                std::memset(data_, 0, newCapacity * sizeof(double));
                return;
            }
            release();
            size_t bytes = newCapacity * sizeof(double);
            if (posix_memalign(reinterpret_cast<void**>(&data_), 64, bytes) != 0 || !data_) {
                throw std::bad_alloc();
            }
            std::memset(data_, 0, bytes);
            capacity_ = newCapacity;
        }

        void clear(size_t count) {
            if (data_ && count <= capacity_) {
                std::memset(data_, 0, count * sizeof(double));
            }
        }

        double* data() noexcept { return data_; }
        const double* data() const noexcept { return data_; }
        size_t capacity() const noexcept { return capacity_; }

    private:
        size_t capacity_;
        double* data_;

        void release() noexcept {
            if (data_) {
                free(data_);
                data_ = nullptr;
                capacity_ = 0;
            }
        }
    };

} // namespace vibeforge

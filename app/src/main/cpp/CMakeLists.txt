# manager/app/src/main/cpp/CMakeLists.txt
cmake_minimum_required(VERSION 3.18.1)

project("kernelsu")

add_library(kernelsu
        SHARED
        jni.cc
        ksu.cc      # Add modern ioctl implementation
        legacy.cc   # Keep legacy prctl fallback
        )

find_library(log-lib log)
target_link_libraries(kernelsu ${log-lib})

cmake_minimum_required(VERSION 3.22.1)
project(aetherv_ps2 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Keep AetherV's JNI shim as a separate target while configuring the real
# ARMSX2 Android project from its own CMake entry point. ARMSX2 computes its
# source root relative to that entry point, so do not add the repository root
# or the desktop PCSX2 CMakeLists here.
set(ARMSX2_ANDROID_CMAKE
    "${CMAKE_CURRENT_SOURCE_DIR}/../../../../third_party/ARMSX2/platforms/android/app/src/main/cpp")
if(NOT EXISTS "${ARMSX2_ANDROID_CMAKE}/CMakeLists.txt")
    message(FATAL_ERROR
        "ARMSX2 Android source tree missing. Initialize submodules: git submodule update --init --recursive")
endif()

add_subdirectory("${ARMSX2_ANDROID_CMAKE}" "${CMAKE_CURRENT_BINARY_DIR}/armsx2")

# AetherV JNI adapter. The real ARMSX2 core is built by the emucore target
# above and packaged by Android Gradle's externalNativeBuild integration.
add_library(aetherv_ps2 SHARED
    aetherv_jni.cpp
)

find_library(log-lib log)
find_library(android-lib android)

target_link_libraries(aetherv_ps2
    ${android-lib}
    ${log-lib}
)

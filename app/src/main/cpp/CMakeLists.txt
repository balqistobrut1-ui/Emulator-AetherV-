cmake_minimum_required(VERSION 3.22.1)
project(aetherv_ps2 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(aetherv_ps2 SHARED
    aetherv_jni.cpp
)

find_library(log-lib log)
find_library(android-lib android)

target_link_libraries(aetherv_ps2
    ${android-lib}
    ${log-lib}
)

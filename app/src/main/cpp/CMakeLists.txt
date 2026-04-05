cmake_minimum_required(VERSION 3.22.1)
project("zenflow" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Find Vulkan from the NDK
find_package(Vulkan REQUIRED)

add_library(zenflow_native SHARED
    zenflow_jni.cpp
    vulkan_engine.cpp
    vulkan_engine.h
    audio_engine.cpp
    audio_engine.h
)

target_include_directories(zenflow_native PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${Vulkan_INCLUDE_DIRS}
)

target_link_libraries(zenflow_native
    Vulkan::Vulkan
    android
    log
    OpenSLES
    aaudio
)

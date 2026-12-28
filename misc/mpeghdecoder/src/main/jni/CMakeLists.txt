cmake_minimum_required(VERSION 3.22.1 FATAL_ERROR)
project(mpeghJNI C CXX)

set(CMAKE_CXX_STANDARD 11)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

if(ANDROID_ABI MATCHES "armeabi-v7a")
  add_compile_options("-mfpu=neon" "-marm" "-fPIC")
endif()

set(mpeghdec_BUILD_DECODER ON CACHE BOOL "" FORCE)
set(mpeghdec_BUILD_UIMANAGER OFF CACHE BOOL "" FORCE)
set(mpeghdec_BUILD_BINARIES OFF CACHE BOOL "" FORCE)
set(mpeghdec_BUILD_DOC OFF CACHE BOOL "" FORCE)

add_subdirectory(libmpegh EXCLUDE_FROM_ALL)
include_directories(libmpegh/include)

add_library(mpeghJNI SHARED mpegh_jni.cpp)
target_link_options(mpeghJNI PRIVATE "-Wl,-z,max-page-size=16384")
find_library(android_log_lib log)
target_link_libraries(mpeghJNI PRIVATE android mpeghdec m ${android_log_lib})

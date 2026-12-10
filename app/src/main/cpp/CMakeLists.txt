cmake_minimum_required(VERSION 3.22.1)
project("vibeforge_engine")

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
add_link_options("-Wl,-z,max-page-size=16384")

set(LAME_DIR ${CMAKE_CURRENT_SOURCE_DIR}/third_party/lame)

include_directories(
        ${CMAKE_CURRENT_SOURCE_DIR}
        ${CMAKE_CURRENT_SOURCE_DIR}/core
        ${CMAKE_CURRENT_SOURCE_DIR}/dsp
        ${CMAKE_CURRENT_SOURCE_DIR}/ai
        ${CMAKE_CURRENT_SOURCE_DIR}/engine
)

file(GLOB LAME_C_FILES "${LAME_DIR}/*.c")
list(REMOVE_ITEM LAME_C_FILES "${LAME_DIR}/mpglib_interface.c")
list(LENGTH LAME_C_FILES LAME_COUNT)

if(LAME_COUNT GREATER 0)
    message(STATUS "VibeForge: LAME MP3 enkoder topildi (${LAME_COUNT} ta fayl)")
    include_directories(${LAME_DIR})
    add_compile_definitions(
            HAS_LAME_MP3=1
            HAVE_MPGLIB=0
            STDC_HEADERS=1
            ieee754_float32_t=float
            ieee754_float64_t=double
    )
    set_source_files_properties(${LAME_C_FILES} PROPERTIES COMPILE_FLAGS "-O3 -march=armv8-a+simd -ffast-math -w")
else()
    message(WARNING "VibeForge: LAME MP3 fayllari topilmadi!")
endif()

add_library(vibeforge_engine SHARED
        native_bridge.cpp
        engine/StudioBatchEngine.cpp
        engine/OboeLivePlayer.cpp
        ${LAME_C_FILES}
)

target_link_libraries(vibeforge_engine android log OpenSLES)

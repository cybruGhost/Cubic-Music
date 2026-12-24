cmake_minimum_required(VERSION 3.22.1)
project(itune_native LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_library(android-lib android)
find_library(jnigraphics-lib jnigraphics)
find_library(log-lib log)

add_library(itune_artwork SHARED dynamic_artwork.cpp)
target_link_libraries(itune_artwork PRIVATE ${android-lib} ${jnigraphics-lib})
target_compile_options(itune_artwork PRIVATE -Wall -Wextra $<$<CONFIG:Release>:-O3>)

add_library(itune_audio SHARED bit_perfect_audio.cpp transition_dsp.cpp)
target_link_libraries(itune_audio PRIVATE ${android-lib})
target_compile_options(itune_audio PRIVATE -O3 -ffp-contract=fast -Wall -Wextra)
target_link_options(itune_audio PRIVATE "-Wl,-z,max-page-size=16384")

# 3D Sims native HRTF + stem splitter + room engine (libitune_stage.so)
add_library(itune_stage SHARED
    stage/splitter.cpp
    stage/hrtf.cpp
    stage/tail.cpp
    stage/engine.cpp
    stage/stage_jni.cpp)
target_compile_options(itune_stage PRIVATE -O3 -ffp-contract=fast -Wall -fvisibility=hidden)
target_link_options(itune_stage PRIVATE "-Wl,-z,max-page-size=16384")

# Sound Mixer EEL2 sandbox compiler + DSP rack (libitune_fx.so)
file(GLOB_RECURSE EEL2_SOURCES CONFIGURE_DEPENDS third_party/jamesdsp_eel2/*.c)
add_library(jamesdsp_eel2 STATIC ${EEL2_SOURCES})
target_include_directories(jamesdsp_eel2 PUBLIC third_party/jamesdsp_eel2)
target_compile_definitions(jamesdsp_eel2 PUBLIC CUSTOM_CMD ITUNE_EEL_SANDBOX)
target_compile_options(jamesdsp_eel2 PRIVATE -std=gnu11 -O2 -w -fPIC -fvisibility=hidden
    -Wno-error=implicit-function-declaration -Wno-error=int-conversion -Wno-error=incompatible-pointer-types -Wno-error=implicit-int)

add_library(itune_fx SHARED
    fx/engine.cpp
    fx/engine_build.cpp
    fx/model.cpp
    fx/liveprog.cpp
    fx/native_plugin.cpp
    fx/tail.cpp
    fx/fx_jni.cpp
    fx/plugins/builtin.cpp
    fx/reverb/progenitor.cpp)
target_include_directories(itune_fx PRIVATE fx)
target_compile_options(itune_fx PRIVATE -O3 -ffp-contract=fast -Wall -fvisibility=hidden)
target_link_libraries(itune_fx PRIVATE jamesdsp_eel2 ${log-lib} dl)
target_link_options(itune_fx PRIVATE "-Wl,-z,max-page-size=16384")

cmake_minimum_required(VERSION 3.22.1)

project(NetHack VERSION 3.7)

if(CMAKE_BUILD_TYPE)
    message("Build type: ${CMAKE_BUILD_TYPE}.")
endif()

message(WARNING "Building NetHack version: ${NetHack_VERSION}.")

add_compile_definitions(
        ANDROID
        NOCRASHREPORT
        SND_LIB_ANDSOUND
        NOTTYGRAPHICS
        ZLIB_COMP
        DEFAULT_WINDOW_SYS="and")

if(IS_CN_CORE)
    add_compile_definitions(ANDROID_CN_CORE)
endif()

message(WARNING "NetHack_BINARY_DIR: ${NetHack_BINARY_DIR}.")

# Lua bundled with the NetHack core.
set(LUA_SRC_DIR ${CMAKE_CURRENT_SOURCE_DIR}/NetHack/nhlua/lua/src)
set(LUA_INCLUDE ${LUA_SRC_DIR})
file(GLOB LUA_SRC CONFIGURE_DEPENDS "${LUA_SRC_DIR}/*.c")
list(REMOVE_ITEM LUA_SRC "${LUA_SRC_DIR}/lua.c" "${LUA_SRC_DIR}/luac.c")
add_library(nethack_lua STATIC ${LUA_SRC})
target_include_directories(nethack_lua PUBLIC ${LUA_INCLUDE})

file(GLOB NETHACK_CORE CONFIGURE_DEPENDS "NetHack/src/*.c")
file(GLOB ANDROID_SRC CONFIGURE_DEPENDS "android/*.c")

set(NETHACK_SRC
        ${NETHACK_CORE}
        ${ANDROID_SRC}
        "NetHack/sys/share/posixregex.c"
        "NetHack/sys/share/ioctl.c"
        "NetHack/sys/share/unixtty.c"
        "NetHack/sys/unix/unixres.c"
        "tile.c"
)

add_library(${CMAKE_PROJECT_NAME} SHARED ${NETHACK_SRC})
target_include_directories(
        ${CMAKE_PROJECT_NAME} PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}/NetHack/include
        ${CMAKE_CURRENT_SOURCE_DIR}
        ${CMAKE_CURRENT_SOURCE_DIR}/android
        ${LUA_INCLUDE})

target_link_libraries(${CMAKE_PROJECT_NAME} nethack_lua android log z)

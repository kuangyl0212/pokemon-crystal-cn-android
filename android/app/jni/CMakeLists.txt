cmake_minimum_required(VERSION 3.16)

project(gbrecomp_android_host C CXX)

if(NOT DEFINED SDL2_SOURCE_DIR OR SDL2_SOURCE_DIR STREQUAL "")
    if(DEFINED ENV{SDL2_SOURCE_DIR} AND NOT "$ENV{SDL2_SOURCE_DIR}" STREQUAL "")
        set(SDL2_SOURCE_DIR "$ENV{SDL2_SOURCE_DIR}")
    endif()
endif()

if(NOT DEFINED SDL2_SOURCE_DIR OR SDL2_SOURCE_DIR STREQUAL "")
    message(FATAL_ERROR "SDL2_SOURCE_DIR is required. Set the Gradle property or environment variable SDL2_SOURCE_DIR to an SDL2 source checkout.")
endif()

get_filename_component(SDL2_SOURCE_DIR "${SDL2_SOURCE_DIR}" ABSOLUTE)
if(NOT EXISTS "${SDL2_SOURCE_DIR}/CMakeLists.txt")
    message(FATAL_ERROR "SDL2_SOURCE_DIR='${SDL2_SOURCE_DIR}' does not point to an SDL2 source tree.")
endif()

add_subdirectory("${SDL2_SOURCE_DIR}" SDL EXCLUDE_FROM_ALL)
add_subdirectory(src)

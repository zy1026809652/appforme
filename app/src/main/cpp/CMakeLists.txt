cmake_minimum_required(VERSION 3.22.1)
project("findx9pro_telemetry_native")

add_library(
    findx9pro_telemetry_native
    SHARED
    native_telemetry.cpp
)

find_library(log-lib log)

target_link_libraries(
    findx9pro_telemetry_native
    ${log-lib}
    m
)

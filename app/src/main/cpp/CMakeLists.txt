cmake_minimum_required(VERSION 3.22.1)
project(qsoft8 C)
add_library(qsoft8 SHARED jni.c qso_ft8.c
    ft8_lib/ft8/constants.c ft8_lib/ft8/crc.c ft8_lib/ft8/decode.c ft8_lib/ft8/encode.c ft8_lib/ft8/ldpc.c ft8_lib/ft8/message.c ft8_lib/ft8/text.c
    ft8_lib/common/monitor.c ft8_lib/fft/kiss_fft.c ft8_lib/fft/kiss_fftr.c)
target_include_directories(qsoft8 PRIVATE . ft8_lib)
target_compile_options(qsoft8 PRIVATE -O2 -fvisibility=hidden)
target_link_libraries(qsoft8 m)
target_link_options(qsoft8 PRIVATE -Wl,-z,max-page-size=16384)

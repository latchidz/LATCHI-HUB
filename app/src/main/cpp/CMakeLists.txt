cmake_minimum_required(VERSION 3.22.1)
project(LatchiWinlator LANGUAGES C CXX)

# A single native compile/link slot bounds memory without changing engine code.
set_property(GLOBAL PROPERTY JOB_POOLS latchi_build=1)
set(CMAKE_JOB_POOL_COMPILE latchi_build)
set(CMAKE_JOB_POOL_LINK latchi_build)


add_subdirectory(winlator)
add_subdirectory(vortekrenderer)
add_subdirectory(virglrenderer)
add_subdirectory(midihandler)
add_subdirectory(libadrenotools)
add_subdirectory(gladiorenderer)
package org.sjhstudio.diary.core.platform

/**
 * 파일을 디스크까지 씀. 쓰고 닫기만 하면 기기가 갑자기 꺼졌을 때 빈 파일로 남을 수 있음
 * 폴더를 주면 그 안에서 바꾼 이름을 디스크까지 씀
 * 쓰지 못하면 okio.IOException
 */
expect fun syncToDisk(path: String)

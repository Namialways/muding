package com.muding.android.service;

import android.os.ParcelFileDescriptor;

interface IShizukuCaptureService {
    /**
     * 通过 screencap 抓取当前屏幕并写入管道返回读端。
     * @param usePng true 使用 `screencap -p` (PNG)，false 使用 `screencap` (raw 像素流，速度更快)
     */
    ParcelFileDescriptor captureScreen(boolean usePng) = 1;
    void destroy() = 16777114;
}

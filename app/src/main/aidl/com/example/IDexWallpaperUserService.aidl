package com.example;

import android.os.Bundle;

interface IDexWallpaperUserService {
    // Wajib oleh Shizuku untuk menghentikan proses UserService secara bersih
    void destroy() = 16777114;

    // Mengembalikan UID proses UserService (2000 = shell)
    int getUid() = 1;

    // Menerapkan Live Wallpaper khusus Samsung DeX dan memverifikasi hasilnya
    Bundle applyDexWallpaper(String componentPackage, String componentClass) = 2;

    // Memeriksa komponen wallpaper DeX & layar HP via semGetWallpaperComponent
    Bundle verifyDexWallpaper(String componentPackage, String componentClass) = 3;
}

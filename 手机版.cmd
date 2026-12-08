@echo off
chcp 65001 >nul
cd /d "%~dp0.."
echo.
echo   汐匀背单词 · 手机版
echo   ----------------------------------------
echo   这个窗口别关，手机连着同一个 Wi-Fi 就能开。
echo.
for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /c:"IPv4"') do (
  for /f "tokens=1" %%b in ("%%a") do echo   手机浏览器打开：  http://%%b:8899/mobile/
)
echo.
echo   （上面有几行就试几个，一般是你 Wi-Fi 那个网段的）
echo.
start "" javaw -cp mobile WebServe 8899 "%CD%"
echo   服务已启动，关窗口即停。
pause

@echo off
chcp 65001 >nul
title SLRP - 停止全部服务

echo 正在停止 SLRP 相关进程 ...

for %%P in (8080 8081 8082 8083 8761 5173 5174) do (
    for /f "tokens=5" %%A in ('netstat -ano ^| findstr ":%%P" ^| findstr "LISTENING"') do (
        echo   停止端口 %%P  pid=%%A
        taskkill /F /PID %%A >nul 2>&1
    )
)

echo.
echo 以上端口已释放。Redis(6379) 如需停止请手动处理：
echo   taskkill /F /IM redis-server.exe
echo.
pause

@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion
title SLRP - 一键启动

echo ============================================================
echo   闲时预约 SLRP  -  Spring Cloud 线下休闲体验预约平台
echo ============================================================
echo.

REM 本脚本位于 SLRP\backend，工作区根目录（含 .tools）在其上两级
set ROOT=%~dp0
for %%I in ("%ROOT%..\..") do set WORKSPACE=%%~fI
for %%I in ("%ROOT%..\frontend") do set FRONTEND=%%~fI
set LOGS=%WORKSPACE%\.tools\logs
set REDIS_HOME=%WORKSPACE%\.tools\redis
cd /d "%ROOT%"

if not exist "%LOGS%" mkdir "%LOGS%"

REM ---------- 0. 检查 Redis ----------
echo [0/6] 检查 Redis ...
netstat -ano | findstr ":6379" | findstr "LISTENING" >nul
if errorlevel 1 (
    echo       Redis 未运行，尝试启动 ...
    if exist "%REDIS_HOME%\redis-server.exe" (
        start "SLRP-Redis" /min "%REDIS_HOME%\redis-server.exe" "%REDIS_HOME%\slrp-redis.conf"
        timeout /t 2 /nobreak >nul
    ) else (
        echo       [警告] 未找到 .tools\redis\redis-server.exe
        echo       请先解压 Redis 到 .tools\redis 目录，或自行启动 6379 端口。
    )
) else (
    echo       Redis 已在运行
)

REM ---------- 1. Eureka ----------
echo [1/6] 启动注册中心 Eureka :8761 ...
start "SLRP-Eureka" cmd /c "java -jar slrp-eureka\target\slrp-eureka.jar > %LOGS%\eureka.log 2>&1"
call :wait_port 8761 "Eureka" 90

REM ---------- 2. user-service ----------
echo [2/6] 启动用户服务 :8081 ...
start "SLRP-User" cmd /c "java -jar slrp-user\target\slrp-user.jar > %LOGS%\user.log 2>&1"
call :wait_port 8081 "user-service" 120

REM ---------- 3. venue-service ----------
echo [3/6] 启动场馆服务 :8082 ...
start "SLRP-Venue" cmd /c "java -jar slrp-venue\target\slrp-venue.jar > %LOGS%\venue.log 2>&1"
call :wait_port 8082 "venue-service" 120

REM ---------- 4. order-service ----------
echo [4/6] 启动订单服务 :8083 ...
start "SLRP-Order" cmd /c "java -jar slrp-order\target\slrp-order.jar > %LOGS%\order.log 2>&1"
call :wait_port 8083 "order-service" 120

REM ---------- 5. gateway ----------
echo [5/6] 启动网关 :8080 ...
start "SLRP-Gateway" cmd /c "java -jar slrp-gateway\target\slrp-gateway.jar > %LOGS%\gateway.log 2>&1"
call :wait_port 8080 "gateway" 120

REM ---------- 6. 前端 ----------
echo [6/6] 启动前端 ...
if exist "%FRONTEND%\leisure-web-user\node_modules\.bin\vite.cmd" (
    start "SLRP-Web-User" cmd /c "cd /d %FRONTEND%\leisure-web-user && npx vite --host 127.0.0.1 > %LOGS%\web-user.log 2>&1"
    echo       用户端 http://localhost:5173
) else (
    echo       [跳过] leisure-web-user 依赖未装好，请先 cd SLRP\frontend\leisure-web-user 然后 npm install
)
if exist "%FRONTEND%\leisure-web-admin\node_modules\.bin\vite.cmd" (
    start "SLRP-Web-Admin" cmd /c "cd /d %FRONTEND%\leisure-web-admin && npx vite --host 127.0.0.1 > %LOGS%\web-admin.log 2>&1"
    echo       后台端 http://localhost:5174
) else (
    echo       [跳过] leisure-web-admin 依赖未装好，请先 cd SLRP\frontend\leisure-web-admin 然后 npm install
)

echo.
echo ============================================================
echo   全部启动完成
echo ------------------------------------------------------------
echo   网关          http://localhost:8080
echo   Eureka 控制台 http://localhost:8761
echo   用户端        http://localhost:5173
echo   后台端        http://localhost:5174
echo ------------------------------------------------------------
echo   演示账号（密码均 123456，短信验证码固定 123456）
echo     C 端用户   13800000001
echo     商家       13900000001
echo     管理员     13700000001
echo ------------------------------------------------------------
echo   关闭服务请双击 stop-all.bat
echo ============================================================
pause
exit /b 0

:wait_port
set PORT=%~1
set NAME=%~2
set MAX=%~3
set /a N=0
:wait_loop
netstat -ano | findstr ":%PORT%" | findstr "LISTENING" >nul
if not errorlevel 1 (
    echo        %NAME% 已就绪 (:%PORT%)
    exit /b 0
)
set /a N+=1
if !N! geq %MAX% (
    echo        [警告] %NAME% 等待超时，请查看 .tools\logs 下的日志
    exit /b 1
)
timeout /t 1 /nobreak >nul
goto wait_loop

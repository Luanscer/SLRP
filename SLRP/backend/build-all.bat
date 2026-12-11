@echo off
chcp 65001 >nul
setlocal
title SLRP - 一键构建

echo ============================================================
echo   构建全部后端模块（跳过测试）
echo ============================================================
echo.

REM 本脚本位于 SLRP\backend：后端模块就在当前目录，前端在 ..\frontend
set ROOT=%~dp0
for %%I in ("%ROOT%..\..") do set WORKSPACE=%%~fI
for %%I in ("%ROOT%..\frontend") do set FRONTEND=%%~fI
cd /d "%ROOT%"

echo [后端] mvn clean package ...
call D:\apache-maven-3.9.16\bin\mvn.cmd -s "%ROOT%settings.xml" -q -DskipTests clean package
if errorlevel 1 (
    echo.
    echo [失败] 后端构建失败，请检查上方错误
    echo        提示：若报 "Unable to rename xxx.jar to xxx.jar.original"，
    echo              说明服务正在运行并占用 jar，请先执行 stop-all.bat
    pause
    exit /b 1
)
echo [后端] 构建成功
echo.

set NODE_ENV_TMP=%WORKSPACE%\.tools\tmp
if not exist "%NODE_ENV_TMP%" mkdir "%NODE_ENV_TMP%"
set TEMP=%NODE_ENV_TMP%
set TMP=%NODE_ENV_TMP%
set npm_config_cache=%WORKSPACE%\.tools\npm-cache

if exist "%FRONTEND%\leisure-web-user\package.json" (
    echo [用户端] npm install ^&^& vite build ...
    pushd "%FRONTEND%\leisure-web-user"
    REM 用 node_modules\.bin\vite.cmd 判断依赖是否完整：只判断 node_modules 目录存在是不够的，
    REM 安装被中断时目录在、但 .bin 下的可执行入口没生成，此时 npx vite 会报 'vite' is not recognized
    if not exist node_modules\.bin\vite.cmd call npm install --ignore-scripts --registry=https://registry.npmmirror.com
    call npx vite build
    popd
    echo.
)

if exist "%FRONTEND%\leisure-web-admin\package.json" (
    echo [后台端] npm install ^&^& vite build ...
    pushd "%FRONTEND%\leisure-web-admin"
    if not exist node_modules\.bin\vite.cmd call npm install --ignore-scripts --registry=https://registry.npmmirror.com
    call npx vite build
    popd
    echo.
)

echo ============================================================
echo   构建完成
echo ============================================================
pause

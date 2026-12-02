@echo off
rem 双击就能跑：先切到本目录（数据在 data\ 里，跟目录走），再拉起 jar
cd /d "%~dp0"
for %%f in (*.jar) do (
    start "" javaw -jar "%%f"
    goto :eof
)
echo No jar found in this folder.
pause

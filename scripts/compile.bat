@echo off
setlocal
pushd "%~dp0.."

if not exist out mkdir out
for /r "src" %%f in (*.java) do (
    javac -encoding UTF-8 -d out "%%f"
    if errorlevel 1 (
        popd
        exit /b 1
    )
)

popd
echo Compilation succeeded.

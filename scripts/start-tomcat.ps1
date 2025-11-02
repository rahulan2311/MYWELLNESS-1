$ErrorActionPreference = 'Stop'

# Set JRE_HOME to VS Code Java extension JRE (found earlier)
$env:JRE_HOME = 'C:\Users\rrahu\.vscode\extensions\redhat.java-1.46.0-win32-x64\jre\21.0.8-win32-x86_64'

# Start Tomcat from its home dir so CATALINA_HOME is auto-detected
Set-Location -LiteralPath 'C:\tomcat9'
& '.\bin\startup.bat'

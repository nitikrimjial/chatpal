# Creates the ChatPal databases and the app's own MySQL user.
# Asks for the MySQL root password; the app user's password comes from .env.
# Safe to run again: existing databases and data are left alone.

$ErrorActionPreference = 'Stop'

$envFile = Join-Path $PSScriptRoot '..\.env'
if (-not (Test-Path $envFile)) {
    throw 'No .env file found. Copy .env.example to .env and set DB_PASSWORD first.'
}

$settings = @{}
foreach ($line in Get-Content $envFile) {
    if ($line -match '^\s*([A-Z_]+)=(.*)$') { $settings[$Matches[1]] = $Matches[2].Trim() }
}
$user = $settings['DB_USERNAME']
$password = $settings['DB_PASSWORD']
if ($user -notmatch '^\w+$') { throw 'DB_USERNAME in .env must contain only letters, digits and underscores.' }
if ($password -notmatch '^[A-Za-z0-9]{16,}$') { throw 'DB_PASSWORD in .env must be at least 16 letters and digits.' }

$mysql = (Get-Command mysql -ErrorAction Ignore).Source
if (-not $mysql) { $mysql = 'C:\Program Files\MySQL\MySQL Server 9.7\bin\mysql.exe' }
if (-not (Test-Path $mysql)) { throw 'mysql.exe was not found. Is MySQL 9.7 installed?' }

$sql = @"
CREATE DATABASE IF NOT EXISTS chatpal CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS chatpal_test CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS '$user'@'localhost' IDENTIFIED BY '$password';
ALTER USER '$user'@'localhost' IDENTIFIED BY '$password';
GRANT ALL PRIVILEGES ON chatpal.* TO '$user'@'localhost';
GRANT ALL PRIVILEGES ON chatpal_test.* TO '$user'@'localhost';
"@

Write-Host 'Enter the MySQL root password you chose during setup.'
$sql | & $mysql --user=root --password --host=localhost
if ($LASTEXITCODE -ne 0) { throw 'MySQL reported an error, so setup did not finish.' }
Write-Host "Done: databases chatpal and chatpal_test are ready for user '$user'."

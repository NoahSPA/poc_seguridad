#Requires -Version 7.4
[CmdletBinding()]
param(
    [ValidateSet('Plan', 'Apply', 'Verify')][string] $Mode = 'Plan',
    [string] $CredentialDirectory = (Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'UNIJUD-Cryptolab-2645338438'),
    [string] $Jar = (Join-Path $PSScriptRoot '../backend/target/unijud-poc-0.1.0-SNAPSHOT.jar'),
    [string] $JavaHome = (Join-Path $PSScriptRoot '../.tools/jdk-25.0.5.1+2')
)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$containerName = 'unijud-crypto-oracle-20261213'
$container = @(docker inspect --type container $containerName | ConvertFrom-Json)
if ($container.Count -ne 1 -or $container[0].Name -cne "/$containerName" -or
    $container[0].State.Status -ne 'running' -or $container[0].HostConfig.NetworkMode -ne 'none' -or
    @($container[0].HostConfig.PortBindings.PSObject.Properties).Count -ne 0) {
    throw 'El contenedor no cumple las condiciones de aislamiento requeridas.'
}
$targetId = $container[0].Id
$accounts = @('JUDICIAL_OWNER','UNIJUD_APP','CRYPTO_REWRAP','AUDIT_OWNER','AUDIT_WRITER','AUDIT_READER')
$guard = @'
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET HEADING OFF FEEDBACK OFF PAGESIZE 0 VERIFY OFF ECHO OFF DEFINE OFF
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM v$database
    WHERE dbid=2645338438 AND name='CRYPT19' AND open_mode='READ WRITE';
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20001,'DBID inesperado'); END IF;
END;
/
ALTER SESSION SET CONTAINER=CRYPTOPDB;
DECLARE
  n NUMBER;
BEGIN
  IF SYS_CONTEXT('USERENV','CON_NAME')<>'CRYPTOPDB' THEN
    RAISE_APPLICATION_ERROR(-20001,'PDB inesperada');
  END IF;
  SELECT COUNT(*) INTO n FROM crypto_owner.crypto_activacion WHERE id=1 AND estado='CLOSED';
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20001,'Gate no cerrado'); END IF;
  SELECT COUNT(*) INTO n FROM dba_users WHERE username='CRYPTO_OWNER' AND authentication_type='NONE';
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20001,'CRYPTO_OWNER debe conservar NO AUTHENTICATION'); END IF;
END;
/
'@
function Invoke-LabSql([string]$Sql) {
    # SQLPlus receives the SQL via stdin. Never return raw SQLPlus diagnostics.
    $PSNativeCommandUseErrorActionPreference = $false
    $output = ($guard + "`n" + $Sql + "`nEXIT SUCCESS`n") |
        docker exec -i -u oracle -e ORACLE_SID=CRYPT19 $targetId sqlplus -L -S '/ as sysdba' 2>&1
    $status = [regex]::Match((@($output) -join ' '), 'ORA-\d{5}|SP2-\d{4}').Value
    if ($LASTEXITCODE -ne 0 -or $status) {
        throw "Falló SQLPlus en el laboratorio. $status"
    }
    @($output | ForEach-Object { ([string]$_).Trim() } | Where-Object { $_ })
}

$identity = Invoke-LabSql @'
SELECT 'DBID=2645338438;PDB=CRYPTOPDB;CRYPTO_OWNER=NONE' FROM dual;
SELECT 'FENCE='||estado||';SEQUENCE='||secuencia FROM crypto_owner.crypto_activacion WHERE id=1;
SELECT username||'='||authentication_type FROM dba_users
WHERE username IN ('JUDICIAL_OWNER','UNIJUD_APP','CRYPTO_REWRAP','AUDIT_OWNER','AUDIT_WRITER','AUDIT_READER')
ORDER BY username;
'@
$identity
if ($Mode -eq 'Plan') {
    'Plan: crear cuentas locales, ejecutar Flyway V1–V6 como propietario, aprovisionar auditoría y comprobar permisos con el gate cerrado.'
    return
}
if (!$IsWindows) { throw 'Este flujo usa permisos ACL de Windows para la custodia externa.' }
Invoke-LabSql @'
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM dba_tables WHERE owner='AUDIT_OWNER'
    AND table_name IN ('EVENTO_AUDITORIA','DELEGACION_CAUSA','REVOCACION_DELEGACION');
  IF n NOT IN (0,3) THEN RAISE_APPLICATION_ERROR(-20002,'Esquema de auditoría parcial'); END IF;
END;
/
'@
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$CredentialDirectory = [IO.Path]::GetFullPath($CredentialDirectory)
$relative = [IO.Path]::GetRelativePath($repo,$CredentialDirectory)
if ((![IO.Path]::IsPathRooted($relative) -and !$relative.StartsWith('..\')) -or $CredentialDirectory.Contains(',')) {
    throw 'La custodia debe ubicarse fuera del repositorio, en una ruta compatible con Docker.'
}
$operatorSid = [Security.Principal.WindowsIdentity]::GetCurrent().User
$allowed = @($operatorSid.Value,'S-1-5-18','S-1-5-32-544')
function Set-PrivateDirectory([string]$Path) {
    $null = [IO.Directory]::CreateDirectory($Path)
    $acl = Get-Acl -LiteralPath $Path
    $acl.SetAccessRuleProtection($true,$false)
    $acl.SetAccessRule([Security.AccessControl.FileSystemAccessRule]::new(
        $operatorSid,'FullControl','ContainerInherit,ObjectInherit','None','Allow'))
    Set-Acl -LiteralPath $Path -AclObject $acl
}
function Assert-PrivateItem([string]$Path) {
    $item = Get-Item -LiteralPath $Path -Force
    for ($cursor=$item; $cursor; $cursor=if ($cursor.PSIsContainer -or $cursor -is [IO.DirectoryInfo]) { $cursor.Parent } else { $cursor.Directory }) {
        if ($cursor.Attributes.HasFlag([IO.FileAttributes]::ReparsePoint)) {
            throw 'La ruta de custodia no admite enlaces ni puntos de reanálisis.'
        }
    }
    $acl = Get-Acl -LiteralPath $Path
    if ($acl.GetOwner([Security.Principal.SecurityIdentifier]).Value -notin $allowed) {
        throw 'Propietario de custodia inválido.'
    }
    foreach ($rule in $acl.GetAccessRules($true,$true,[Security.Principal.SecurityIdentifier])) {
        if ($rule.AccessControlType -eq 'Allow' -and $rule.IdentityReference.Value -notin $allowed) {
            throw 'La custodia concede acceso adicional.'
        }
    }
}
$jarPath = (Get-Item -LiteralPath $Jar).FullName
$javaCompiler = (Get-Item -LiteralPath (Join-Path $JavaHome 'bin/javac.exe')).FullName
$runnerImage = [string](docker image inspect unijud-poc:local --format '{{.Id}}')
if ($runnerImage -notmatch '^sha256:[0-9a-f]{64}$') { throw 'Imagen runner local no disponible.' }
if ($Mode -eq 'Apply' -and !(Test-Path -LiteralPath $CredentialDirectory)) { Set-PrivateDirectory $CredentialDirectory }
Assert-PrivateItem $CredentialDirectory
$commands = [Collections.Generic.List[string]]::new()
foreach ($account in $accounts) {
    $file = Join-Path $CredentialDirectory $account
    if (!(Test-Path -LiteralPath $file)) {
        if ($Mode -ne 'Apply' -or "$account=PASSWORD" -in $identity) {
            throw "Falta la credencial local de $account."
        }
        [IO.File]::WriteAllText($file,'Aa1_' + [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(12)))
    }
    Assert-PrivateItem $file
    $password = [IO.File]::ReadAllText($file)
    if ($password -cnotmatch '^Aa1_[0-9A-F]{24}$') { throw "Formato de credencial inválido para $account." }
    if ($Mode -eq 'Apply') {
        if ("$account=NONE" -in $identity) {
            $commands.Add("ALTER USER $account IDENTIFIED BY `"$password`";")
        } elseif ("$account=PASSWORD" -notin $identity) {
            if ($identity -match "^$account=") { throw "Autenticación inesperada para $account." }
            $commands.Add("CREATE USER $account IDENTIFIED BY `"$password`" DEFAULT TABLESPACE USERS;")
        }
        $commands.Add("GRANT CREATE SESSION TO $account;")
    }
    $password = $null
}

$stage = Join-Path ([IO.Path]::GetTempPath()) ('unijud-cryptolab-run-' + [guid]::NewGuid().ToString('N'))
$null = [IO.Directory]::CreateDirectory($stage)
try {
    $archive = [IO.Compression.ZipFile]::OpenRead($jarPath)
    try {
        foreach ($entry in $archive.Entries) {
            if (!$entry.Name -or $entry.FullName -cnotmatch '^BOOT-INF/(classes|lib)/' -or $entry.FullName.Contains('..')) { continue }
            $dest = Join-Path $stage $entry.FullName
            $null = [IO.Directory]::CreateDirectory((Split-Path $dest))
            [IO.Compression.ZipFileExtensions]::ExtractToFile($entry,$dest)
        }
    } finally { $archive.Dispose() }
    $migrations = Join-Path $repo 'backend/src/main/resources/db/migration-oracle'
    foreach ($migration in Get-ChildItem -LiteralPath $migrations -Filter '*.sql') {
        $bundled = Join-Path $stage "BOOT-INF/classes/db/migration-oracle/$($migration.Name)"
        if ((Get-FileHash -LiteralPath $migration.FullName).Hash -cne (Get-FileHash -LiteralPath $bundled).Hash) {
            throw "El JAR contiene una migración desactualizada: $($migration.Name)."
        }
    }
    $classPath = (Join-Path $stage 'BOOT-INF/classes') + ';' + (Join-Path $stage 'BOOT-INF/lib/*')
    & $javaCompiler -cp $classPath -d (Join-Path $stage 'BOOT-INF/classes') (Join-Path $PSScriptRoot 'crypto-lab/CryptoLab.java')
    function Invoke-Runner([string]$Phase) {
        docker run --rm --pull=never --network "container:$targetId" --read-only --log-driver none --cap-drop=ALL `
            --security-opt no-new-privileges --tmpfs /tmp:rw,noexec,nosuid,nodev `
            --mount "type=bind,source=$stage,target=/lab,readonly" `
            --mount "type=bind,source=$CredentialDirectory,target=/lab-secrets,readonly" `
            --entrypoint java $runnerImage -cp '/lab/BOOT-INF/classes:/lab/BOOT-INF/lib/*' cl.unijud.poc.shareds.audit.CryptoLab $Phase
    }
    if ($Mode -eq 'Apply') {
        Invoke-LabSql @'
ALTER SESSION SET CONTAINER=CDB$ROOT;
DECLARE
  listener VARCHAR2(4000);
  expected CONSTANT VARCHAR2(120) := '(ADDRESS=(PROTOCOL=TCP)(HOST=127.0.0.1)(PORT=1521))';
BEGIN
  SELECT value INTO listener FROM v$parameter WHERE name='local_listener';
  IF listener IS NULL THEN
    EXECUTE IMMEDIATE 'ALTER SYSTEM SET LOCAL_LISTENER = '''||expected||''' SCOPE=BOTH';
  ELSIF listener<>expected THEN
    RAISE_APPLICATION_ERROR(-20003,'LOCAL_LISTENER no coincide con el laboratorio');
  END IF;
END;
/
ALTER SYSTEM REGISTER;
'@
        $privileges = @'
GRANT CREATE TABLE TO JUDICIAL_OWNER;
GRANT CREATE TABLE TO AUDIT_OWNER;
ALTER USER JUDICIAL_OWNER QUOTA 64M ON USERS;
ALTER USER AUDIT_OWNER QUOTA 64M ON USERS;
'@
        Invoke-LabSql (($commands -join "`n") + "`n" + $privileges)
        $commands.Clear()
        Invoke-Runner 'migrate'
        Invoke-LabSql 'GRANT CREATE SYNONYM TO AUDIT_WRITER, AUDIT_READER;'
        try { Invoke-Runner 'audit' }
        finally { Invoke-LabSql 'REVOKE CREATE SYNONYM FROM AUDIT_WRITER, AUDIT_READER;' }
        $grantScript = Get-Content -Raw -LiteralPath (Join-Path $repo 'sql/crypto-poc/10-judicial-runtime-grants.sql')
        Invoke-LabSql ("ALTER SESSION SET CURRENT_SCHEMA=JUDICIAL_OWNER;`n" + $grantScript + "`n" + @'
ALTER SESSION SET CURRENT_SCHEMA=CRYPTO_OWNER;
MERGE INTO crypto_caso dst
USING (SELECT 'C-310-2026' rit, '564399af-d7e4-485e-a5f7-99d46bbb2db1' doc_id,
              'lector-civil' escritor FROM dual) src
ON (dst.rit=src.rit)
WHEN NOT MATCHED THEN INSERT (rit,doc_id,escritor) VALUES (src.rit,src.doc_id,src.escritor);
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM crypto_caso
  WHERE rit='C-310-2026' AND doc_id='564399af-d7e4-485e-a5f7-99d46bbb2db1' AND escritor='lector-civil';
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20004,'La vinculación existente difiere'); END IF;
END;
/
COMMIT;
'@)
    }
    Invoke-Runner 'verify'
    Invoke-LabSql @'
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM dba_role_privs
    WHERE grantee IN ('CRYPTO_OWNER','JUDICIAL_OWNER','UNIJUD_APP','CRYPTO_REWRAP','AUDIT_OWNER','AUDIT_WRITER','AUDIT_READER');
  IF n<>0 THEN RAISE_APPLICATION_ERROR(-20005,'Roles inesperados en cuentas del laboratorio'); END IF;
  SELECT COUNT(*) INTO n FROM dba_sys_privs WHERE
    (grantee='CRYPTO_OWNER') OR
    (grantee IN ('UNIJUD_APP','CRYPTO_REWRAP') AND privilege NOT IN ('CREATE SESSION')) OR
    (grantee IN ('JUDICIAL_OWNER','AUDIT_OWNER') AND privilege NOT IN ('CREATE SESSION','CREATE TABLE')) OR
    (grantee IN ('AUDIT_WRITER','AUDIT_READER') AND privilege NOT IN ('CREATE SESSION'));
  IF n<>0 THEN RAISE_APPLICATION_ERROR(-20005,'Privilegios de sistema inesperados'); END IF;
END;
/
SELECT username||'='||authentication_type FROM dba_users WHERE username='CRYPTO_OWNER';
SELECT 'FENCE='||estado||';SEQUENCE='||secuencia FROM crypto_owner.crypto_activacion WHERE id=1;
SELECT 'PROTECTED_DOCUMENTS='||COUNT(*) FROM crypto_owner.crypto_documento;
'@
} finally {
    $commands.Clear()
    $candidate = Get-Item -LiteralPath $stage
    if ($candidate.FullName -ceq $stage -and $candidate.Name -match '^unijud-cryptolab-run-[0-9a-f]{32}$' -and
        $candidate.Parent.FullName -eq [IO.Path]::GetTempPath().TrimEnd([IO.Path]::DirectorySeparatorChar)) {
        Remove-Item -LiteralPath $stage -Recurse -Force
    }
}

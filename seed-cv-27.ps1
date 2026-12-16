# seed-cv-27.ps1
# Nap lai 27 CV mau vao he thong qua API that, khong chen thang vao CSDL:
#   dang ky -> xac thuc email -> dang nhap -> tao ho so -> tai CV -> trich xuat
#   -> xac nhan ho so -> xin goi y viec lam.
#
# Vi du:
#   .\seed-cv-27.ps1 -Reset          # xoa 27 tai khoan thu roi nap lai tu dau
#   .\seed-cv-27.ps1                 # chi nap tiep (tai khoan da co thi bo qua)
#
# Yeu cau: backend (8080), ai-service (8000) va PostgreSQL dang chay.
# Can doc logs/api.out.log de lay token xac thuc vi MAIL_ENABLED=false.

param(
    [string]$ApiBase = 'http://localhost:8080/api/v1',
    [string]$ApiLog = 'logs/api.out.log',
    [string]$CvRoot = 'db/data/data/cv',
    [string]$StorageRoot = 'backend/storage/cv',
    [string]$Password = 'Matkhau123',
    [int]$LoginGapSeconds = 7,
    [int]$ExtractionTimeoutSeconds = 180,
    [switch]$Reset
)

$ErrorActionPreference = 'Stop'

# ---------- tien ich goi API ----------
$workDir = Join-Path $env:TEMP ('seed-cv-27-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $workDir | Out-Null
$bodyFile = Join-Path $workDir 'body.json'
$respFile = Join-Path $workDir 'resp.json'

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        $Body,
        [string]$Token,
        [string]$FilePath
    )
    $curlArgs = @('-s', '-o', $respFile, '-w', '%{http_code}', '-X', $Method, ($ApiBase + $Path))
    if ($Token) { $curlArgs += @('-H', "Authorization: Bearer $Token") }
    if ($FilePath) {
        $curlArgs += @('-F', ("file=@" + $FilePath))
    }
    elseif ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 6 -Compress
        [System.IO.File]::WriteAllText($bodyFile, $json, (New-Object System.Text.UTF8Encoding($false)))
        $curlArgs += @('-H', 'Content-Type: application/json', '--data-binary', ('@' + $bodyFile))
    }
    $code = (& curl.exe @curlArgs 2>$null) -join ''
    $text = ''
    if (Test-Path $respFile) { $text = [System.IO.File]::ReadAllText($respFile) }
    if (-not $code) { $code = '0' }
    return [pscustomobject]@{ Status = [int]$code; Body = $text }
}

function Convert-JsonOrNull {
    param([string]$Text)
    if ([string]::IsNullOrWhiteSpace($Text)) { return $null }
    try { return ($Text | ConvertFrom-Json) } catch { return $null }
}

function Get-ThongDiep {
    param($Response)
    $obj = Convert-JsonOrNull $Response.Body
    if ($obj -and $obj.PSObject.Properties.Name -contains 'message') { return [string]$obj.message }
    if ($obj -and $obj.PSObject.Properties.Name -contains 'errorCode') { return [string]$obj.errorCode }
    return ($Response.Body -replace '\s+', ' ')
}

function Get-VerifyToken {
    param([string]$Email, [int]$TimeoutSeconds = 40)
    $pattern = [regex]::Escape($Email) + '.*?/verify-email\?token=([A-Za-z0-9_\-\.]+)'
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-Path $ApiLog) {
            $hit = Select-String -Path $ApiLog -Pattern $pattern | Select-Object -Last 1
            if ($hit) { return $hit.Matches[0].Groups[1].Value }
        }
        Start-Sleep -Milliseconds 500
    }
    return $null
}

function Get-TenTuTep {
    param([string]$FileName)
    # "CV Pham Thao Vy - Business Analyst ...pdf" -> "Pham Thao Vy"
    $base = [System.IO.Path]::GetFileNameWithoutExtension($FileName)
    $base = $base -replace '^CV\s+', ''
    $parts = $base -split '\s+-\s+'
    if ($parts.Count -ge 1 -and $parts[0].Trim().Length -gt 0) { return $parts[0].Trim() }
    return 'Ung vien'
}

# Ten vi tri lay theo thu muc nganh (BA, be, fe, fullstack, ...), khong lay tu ten tep
# vi ten tep co duoi trang thai (Chuan / Loi dinh dang / Thieu ky nang).
function Get-ViTriTuThuMuc {
    param([string]$FolderName)
    $key = ($FolderName -replace '\s+', ' ').Trim().ToLower()
    switch ($key) {
        'ba' { return 'Business Analyst' }
        'be' { return 'Backend Developer' }
        'fe' { return 'Frontend Developer' }
        'fullstack' { return 'Fullstack Developer' }
        'data ai' { return 'Data / AI Engineer' }
        'mobile developer' { return 'Mobile Developer' }
        'qa tester' { return 'QA / Tester' }
        default { return $FolderName }
    }
}

# ---------- buoc 0: xoa 27 tai khoan thu ----------
if ($Reset) {
    Write-Host 'Reset: xoa 27 tai khoan thu cv01..cv27@test.local'

    $envFile = Join-Path (Get-Location) '.env'
    $dbName = 'tuyen_dung'
    $dbUser = 'postgres'
    $dbPass = ''
    if (Test-Path $envFile) {
        foreach ($line in Get-Content $envFile) {
            if ($line -match '^\s*DB_NAME\s*=\s*(.+)$') { $dbName = $Matches[1].Trim() }
            if ($line -match '^\s*DB_USER\s*=\s*(.+)$') { $dbUser = $Matches[1].Trim() }
            if ($line -match '^\s*DB_PASSWORD\s*=\s*(.+)$') { $dbPass = $Matches[1].Trim() }
        }
    }
    $psqlCmd = Get-Command psql -ErrorAction SilentlyContinue
    if ($psqlCmd) {
        $psql = $psqlCmd.Source
    } else {
        $psqlFound = Get-ChildItem -Path 'C:\Program Files\PostgreSQL\*\bin\psql.exe' -ErrorAction SilentlyContinue |
            Sort-Object FullName -Descending | Select-Object -First 1
        $psql = if ($psqlFound) { $psqlFound.FullName } else { 'C:\Program Files\PostgreSQL\17\bin\psql.exe' }
    }
    if (-not (Test-Path $psql)) { throw "Khong tim thay psql tai $psql" }
    $env:PGPASSWORD = $dbPass

    $profileIds = & $psql -h localhost -U $dbUser -d $dbName -t -A -c "select p.profile_id from ho_so_ung_vien p join tai_khoan t on t.account_id = p.account_id where t.email like 'cv%@test.local'"
    foreach ($profileId in $profileIds) {
        $id = ($profileId -as [string]).Trim()
        if (-not $id) { continue }
        $dir = Join-Path $StorageRoot $id
        if (Test-Path $dir) { Remove-Item $dir -Recurse -Force }
    }

    & $psql -h localhost -U $dbUser -d $dbName -c "delete from tai_khoan where email like 'cv%@test.local'" | Out-Null
    Write-Host ("Da xoa tai khoan thu, con lai: " + (& $psql -h localhost -U $dbUser -d $dbName -t -A -c "select count(*) from tai_khoan where email like 'cv%@test.local'"))
}

# ---------- buoc 1: nap 27 CV ----------
$pdfs = Get-ChildItem -Path $CvRoot -Recurse -Filter *.pdf | Sort-Object FullName
if ($pdfs.Count -ne 27) {
    Write-Warning ("Tim thay " + $pdfs.Count + " tep PDF trong " + $CvRoot + " (mong doi 27)")
}

$ketQua = @()
$index = 0
foreach ($pdf in $pdfs) {
    $index++
    $email = ('cv{0:d2}@test.local' -f $index)
    $hoTen = Get-TenTuTep $pdf.Name
    $viTri = Get-ViTriTuThuMuc $pdf.Directory.Parent.Name
    $dong = [ordered]@{ So = $index; Email = $email; DangKy = ''; TrichXuat = ''; XacNhan = ''; GoiY = ''; GhiChu = '' }

    # 1. dang ky
    $reg = Invoke-Api -Method POST -Path '/auth/register' -Body ([ordered]@{
            email           = $email
            password        = $Password
            confirmPassword = $Password
            role            = 'CANDIDATE'
            consent         = $true
        })
    if ($reg.Status -eq 201 -or $reg.Status -eq 200) { $dong.DangKy = 'moi' }
    elseif ($reg.Status -eq 409) { $dong.DangKy = 'da co' }
    else {
        $dong.DangKy = 'loi ' + $reg.Status
        $dong.GhiChu = Get-ThongDiep $reg
        $ketQua += [pscustomobject]$dong
        Write-Host ("[" + $index + "] " + $email + " dang ky that bai: " + $dong.GhiChu)
        continue
    }

    # 2. xac thuc email (lay token tu log vi MAIL_ENABLED=false)
    if ($dong.DangKy -eq 'moi') {
        $token = Get-VerifyToken -Email $email
        if (-not $token) {
            $dong.GhiChu = 'khong thay token xac thuc trong log'
            $ketQua += [pscustomobject]$dong
            Write-Host ("[" + $index + "] " + $email + " khong thay token xac thuc")
            continue
        }
        $verify = Invoke-Api -Method GET -Path ('/auth/verify-email?token=' + $token)
        if ($verify.Status -ne 200) {
            $dong.GhiChu = 'xac thuc loi ' + $verify.Status
            $ketQua += [pscustomobject]$dong
            Write-Host ("[" + $index + "] " + $email + " xac thuc loi: " + (Get-ThongDiep $verify))
            continue
        }
    }

    # 3. dang nhap (gia nhi, tranh rate limit 10 lan/60 giay)
    Start-Sleep -Seconds $LoginGapSeconds
    $login = Invoke-Api -Method POST -Path '/auth/login' -Body ([ordered]@{ email = $email; password = $Password })
    if ($login.Status -ne 200) {
        $dong.GhiChu = 'dang nhap loi ' + $login.Status + ': ' + (Get-ThongDiep $login)
        $ketQua += [pscustomobject]$dong
        Write-Host ("[" + $index + "] " + $email + " dang nhap loi: " + $dong.GhiChu)
        continue
    }
    $jwt = (Convert-JsonOrNull $login.Body).accessToken

    # 4. tao ho so (neu chua co)
    $hoSo = Invoke-Api -Method POST -Path '/candidates/me/profile' -Token $jwt -Body ([ordered]@{
            fullName         = $hoTen
            email            = $email
            phone            = '0900000000'
            location         = 'TP. Ho Chi Minh'
            desiredSalaryMin = 10000000
            desiredSalaryMax = 25000000
            desiredPosition  = $viTri
            workType         = 'FULLTIME'
        })
    if ($hoSo.Status -ne 201 -and $hoSo.Status -ne 200 -and $hoSo.Status -ne 409) {
        $dong.GhiChu = 'tao ho so loi ' + $hoSo.Status + ': ' + (Get-ThongDiep $hoSo)
        $ketQua += [pscustomobject]$dong
        Write-Host ("[" + $index + "] " + $email + " tao ho so loi: " + $dong.GhiChu)
        continue
    }

    # 4b. bo qua tai khoan da co CV (chay lai nhieu lan khong bi trung tep)
    $dsCv = Invoke-Api -Method GET -Path '/candidates/me/cvs' -Token $jwt
    $cvCu = Convert-JsonOrNull $dsCv.Body
    if ($dsCv.Status -eq 200 -and $cvCu -and @($cvCu).Count -gt 0) {
        $dong.TrichXuat = 'da co CV'
        $dong.GhiChu = 'bo qua'
        $ketQua += [pscustomobject]$dong
        Write-Host ("[" + $index + "] " + $email + " da co CV, bo qua")
        continue
    }

    # 5. tai CV
    # PowerShell 5.1 chuyen tham so cho curl.exe theo bang ma ANSI nen duong dan co tieng Viet
    # se bi hong; chep tam sang ten tep chi co ASCII roi moi tai len.
    $tenTepAnToan = (('cv{0:d2} {1}' -f $index, $viTri) -replace '[\\/:*?"<>|]', '-')
    $tepTam = Join-Path $workDir ($tenTepAnToan + '.pdf')
    [System.IO.File]::Copy($pdf.FullName, $tepTam, $true)
    $upload = Invoke-Api -Method POST -Path '/candidates/me/cvs/upload' -Token $jwt -FilePath $tepTam
    if ($upload.Status -ne 201) {
        $dong.TrichXuat = 'tai len loi ' + $upload.Status
        $dong.GhiChu = Get-ThongDiep $upload
        $ketQua += [pscustomobject]$dong
        Write-Host ("[" + $index + "] " + $email + " tai CV loi: " + $dong.GhiChu)
        continue
    }
    $cvId = (Convert-JsonOrNull $upload.Body).cvId

    # 6. cho trich xuat
    $deadline = (Get-Date).AddSeconds($ExtractionTimeoutSeconds)
    $trangThai = 'PENDING'
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 2
        $st = Invoke-Api -Method GET -Path ('/candidates/me/cvs/' + $cvId + '/extraction') -Token $jwt
        $obj = Convert-JsonOrNull $st.Body
        if ($obj -and $obj.extractionStatus) { $trangThai = [string]$obj.extractionStatus }
        if ($trangThai -eq 'DONE' -or $trangThai -eq 'FAILED') { break }
    }
    $dong.TrichXuat = $trangThai
    if ($trangThai -ne 'DONE') {
        $dong.GhiChu = 'trich xuat ' + $trangThai
        $ketQua += [pscustomobject]$dong
        Write-Host ("[" + $index + "] " + $email + " trich xuat " + $trangThai)
        continue
    }

    # 7. xac nhan ho so
    $confirm = Invoke-Api -Method PUT -Path '/candidates/me/profile/confirm' -Token $jwt
    $dong.XacNhan = if ($confirm.Status -eq 200) { 'ok' } else { 'loi ' + $confirm.Status }

    # 8. xin goi y (202 = nhan yeu cau) va doc ket qua
    $refresh = Invoke-Api -Method POST -Path '/candidates/me/recommendations/refresh' -Token $jwt
    $soGoiY = 0
    $truoc = -1
    $deadline = (Get-Date).AddSeconds(60)
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 2
        $reco = Invoke-Api -Method GET -Path '/candidates/me/recommendations?limit=10' -Token $jwt
        $ro = Convert-JsonOrNull $reco.Body
        if ($ro -and $ro.PSObject.Properties.Name -contains 'items') { $soGoiY = @($ro.items).Count }
        # dung khi so goi y khong tang them nua (lan dau chi thay mot phan)
        if ($soGoiY -gt 0 -and $soGoiY -eq $truoc) { break }
        $truoc = $soGoiY
    }
    $dong.GoiY = [string]$soGoiY

    $ketQua += [pscustomobject]$dong
    Write-Host ("[" + $index + "/" + $pdfs.Count + "] " + $email + " | " + $hoTen + " | CV " + $trangThai + " | goi y " + $soGoiY)
}

# ---------- tong ket ----------
Write-Host ''
Write-Host '=== Tong ket ==='
$ketQua | Format-Table -AutoSize | Out-String -Width 200 | Write-Host
$ok = @($ketQua | Where-Object { $_.TrichXuat -eq 'DONE' }).Count
$xacNhan = @($ketQua | Where-Object { $_.XacNhan -eq 'ok' }).Count
$coGoiY = @($ketQua | Where-Object { [int]$_.GoiY -gt 0 }).Count
Write-Host ("Trich xuat DONE: " + $ok + "/" + $ketQua.Count + " | Xac nhan: " + $xacNhan + " | Co goi y: " + $coGoiY)

Remove-Item $workDir -Recurse -Force -ErrorAction SilentlyContinue

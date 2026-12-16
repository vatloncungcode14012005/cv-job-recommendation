# seed-tin-40.ps1
# Tao 40 tin tuyen dung mau qua API that (khong ghi thang vao CSDL):
#   dang ky nha tuyen dung -> xac thuc email -> dang nhap -> tao ho so cong ty
#   -> tao 40 tin nhap -> gui duyet -> admin duyet -> cho AI phan tich (vector)
#   -> do lai so goi y hien thi cua 27 ung vien thu cv01..cv27.
#
# Vi du:
#   .\seed-tin-40.ps1 -Reset     # xoa 4 tai khoan ntd01..ntd04 (kem tin cua ho) roi nap lai
#   .\seed-tin-40.ps1            # chi nap tiep; nha tuyen dung da du tin thi bo qua
#
# Yeu cau: backend (8080), ai-service (8000) va PostgreSQL dang chay.

param(
    [string]$ApiBase = 'http://localhost:8080/api/v1',
    [string]$ApiLog = 'logs/api.out.log',
    [string]$Password = 'Matkhau123',
    [int]$EmployerCount = 4,
    [int]$JobsPerEmployer = 10,
    [int]$LoginGapSeconds = 7,
    [int]$VectorTimeoutSeconds = 300,
    [switch]$Reset,
    [switch]$SkipMeasure
)

$ErrorActionPreference = 'Stop'

# ---------- doc .env ----------
$envFile = Join-Path (Get-Location) '.env'
$cauHinh = @{}
if (Test-Path $envFile) {
    foreach ($line in Get-Content $envFile) {
        if ($line -match '^\s*#' -or $line -notmatch '=') { continue }
        $k, $v = $line -split '=', 2
        $cauHinh[$k.Trim()] = $v.Trim()
    }
}
$dbName = if ($cauHinh['DB_NAME']) { $cauHinh['DB_NAME'] } else { 'tuyen_dung' }
$dbUser = if ($cauHinh['DB_USER']) { $cauHinh['DB_USER'] } else { 'postgres' }
$dbPass = if ($cauHinh['DB_PASSWORD']) { $cauHinh['DB_PASSWORD'] } else { '' }
$adminEmail = if ($cauHinh['ADMIN_EMAIL']) { $cauHinh['ADMIN_EMAIL'] } else { 'admin@tuyendung.local' }
$adminPass = $cauHinh['ADMIN_PASSWORD']
$psqlCmd = Get-Command psql -ErrorAction SilentlyContinue
if ($psqlCmd) {
    $psql = $psqlCmd.Source
} else {
    $psqlFound = Get-ChildItem -Path 'C:\Program Files\PostgreSQL\*\bin\psql.exe' -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending | Select-Object -First 1
    $psql = if ($psqlFound) { $psqlFound.FullName } else { 'C:\Program Files\PostgreSQL\17\bin\psql.exe' }
}

# ---------- tien ich goi API ----------
$workDir = Join-Path $env:TEMP ('seed-tin-40-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $workDir | Out-Null
$bodyFile = Join-Path $workDir 'body.json'
$respFile = Join-Path $workDir 'resp.json'

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        $Body,
        [string]$Token
    )
    $curlArgs = @('-s', '-o', $respFile, '-w', '%{http_code}', '-X', $Method, ($ApiBase + $Path))
    if ($Token) { $curlArgs += @('-H', "Authorization: Bearer $Token") }
    if ($null -ne $Body) {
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

function Invoke-DangNhap {
    param([string]$Email, [string]$MatKhau)
    $login = Invoke-Api -Method POST -Path '/auth/login' -Body ([ordered]@{ email = $Email; password = $MatKhau })
    if ($login.Status -ne 200) { throw ("Dang nhap " + $Email + " loi " + $login.Status + ": " + (Get-ThongDiep $login)) }
    return (Convert-JsonOrNull $login.Body).accessToken
}

function Get-DanhMuc {
    param([string]$Loai)
    $res = Invoke-Api -Method GET -Path ('/categories?type=' + $Loai)
    if ($res.Status -ne 200) { throw ("Khong doc duoc danh muc " + $Loai + " (HTTP " + $res.Status + ")") }
    return @(Convert-JsonOrNull $res.Body)
}

# Chon ky nang tu danh muc theo tu khoa; thieu thi lay bu tu danh sach day du.
function Get-KyNangTheoNhom {
    param($TatCa, $Khoa, [int]$SoLuong, [int]$Lech = 0)
    $khop = @()
    foreach ($k in $Khoa) {
        foreach ($s in $TatCa) {
            if ($s.name.ToLower().Contains($k.ToLower()) -and -not ($khop | Where-Object { $_.categoryId -eq $s.categoryId })) {
                $khop += $s
            }
        }
    }
    if ($khop.Count -eq 0) { $khop = @($TatCa) }
    $ketQua = @()
    for ($i = 0; $i -lt $SoLuong; $i++) {
        $chon = $khop[(($Lech + $i) % $khop.Count)]
        if (-not ($ketQua | Where-Object { $_.categoryId -eq $chon.categoryId })) { $ketQua += $chon }
    }
    $bu = 0
    while ($ketQua.Count -lt $SoLuong -and $bu -lt $TatCa.Count) {
        $chon = $TatCa[(($Lech + $ketQua.Count + $bu) % $TatCa.Count)]
        if (-not ($ketQua | Where-Object { $_.categoryId -eq $chon.categoryId })) { $ketQua += $chon }
        $bu++
    }
    return $ketQua
}

# ---------- buoc 0: xoa 4 tai khoan nha tuyen dung thu ----------
if ($Reset) {
    Write-Host 'Reset: xoa tai khoan nha tuyen dung thu ntd01..ntd04@test.local va tin cua ho'
    if (-not (Test-Path $psql)) { throw "Khong tim thay psql tai $psql" }
    $env:PGPASSWORD = $dbPass
    $dieuKien = "company_id in (select company_id from ho_so_cong_ty where account_id in (select account_id from tai_khoan where email like 'ntd%@test.local'))"
    & $psql -h localhost -U $dbUser -d $dbName -v ON_ERROR_STOP=1 -c "delete from ho_so_ung_tuyen where job_id in (select job_id from tin_tuyen_dung where $dieuKien)" | Out-Null
    & $psql -h localhost -U $dbUser -d $dbName -v ON_ERROR_STOP=1 -c "delete from tin_tuyen_dung where $dieuKien" | Out-Null
    & $psql -h localhost -U $dbUser -d $dbName -v ON_ERROR_STOP=1 -c "delete from tai_khoan where email like 'ntd%@test.local'" | Out-Null
    Write-Host ('Da xoa, con lai: ' + (& $psql -h localhost -U $dbUser -d $dbName -t -A -c "select count(*) from tai_khoan where email like 'ntd%@test.local'"))
}

# ---------- buoc 1: doc danh muc that tu API ----------
$kyNang = Get-DanhMuc -Loai 'SKILL'
$nganh = Get-DanhMuc -Loai 'INDUSTRY'
if ($kyNang.Count -eq 0) { throw 'Danh muc ky nang rong, khong tao duoc tin.' }
if ($nganh.Count -eq 0) { throw 'Danh muc nganh nghe rong, khong tao duoc tin.' }
$nganhCntt = $nganh | Where-Object { $_.name -like '*Công nghệ thông tin*' } | Select-Object -First 1
if (-not $nganhCntt) { $nganhCntt = $nganh[0] }
Write-Host ("Danh muc: " + $kyNang.Count + " ky nang, " + $nganh.Count + " nganh nghe")

# ---------- buoc 2: khung 10 nhom viec ----------
$nhomViec = @(
    @{ Ten = 'Backend Developer'; Khoa = @('Java', 'Spring Boot', 'Node.js', 'SQL', 'PostgreSQL', 'MySQL', 'SQL Server', '.NET', 'PHP', 'Laravel', 'Django', 'FastAPI', 'Go', 'Ruby', 'Redis') },
    @{ Ten = 'Frontend Developer'; Khoa = @('React', 'Vue.js', 'Angular', 'TypeScript', 'JavaScript', 'HTML/CSS', 'Tailwind CSS', 'Next.js', 'Bootstrap') },
    @{ Ten = 'Fullstack Developer'; Khoa = @('Node.js', 'React', 'Java', 'SQL', 'MongoDB', 'Express.js', 'TypeScript', 'REST') },
    @{ Ten = 'Business Analyst'; Khoa = @('Business Analysis', 'SQL', 'Agile/Scrum', 'Project Management', 'Communication', 'Microsoft Excel') },
    @{ Ten = 'Data / AI Engineer'; Khoa = @('Python', 'Machine Learning', 'Pandas', 'NumPy', 'TensorFlow', 'PyTorch', 'Data Analysis', 'Big Data', 'Apache Spark', 'NLP', 'Deep Learning', 'scikit-learn') },
    @{ Ten = 'Mobile Developer'; Khoa = @('Kotlin', 'Flutter', 'React Native', 'Android', 'iOS', 'Swift') },
    @{ Ten = 'QA / Tester'; Khoa = @('Manual Testing', 'Unit Testing', 'API Testing', 'Selenium', 'JUnit') },
    @{ Ten = 'DevOps Engineer'; Khoa = @('Docker', 'Kubernetes', 'CI/CD', 'AWS', 'Linux', 'Jenkins', 'Terraform', 'Nginx', 'Azure', 'Google Cloud') },
    @{ Ten = 'Marketing Executive'; Khoa = @('SEO', 'Google Ads', 'Facebook Ads', 'Content Marketing', 'Social Media Marketing', 'Email Marketing', 'Google Analytics', 'Copywriting') },
    @{ Ten = 'Sales Executive'; Khoa = @('Sales', 'Customer Service', 'Negotiation', 'Communication', 'Problem Solving') }
)

$bacViec = @(
    @{ Ma = 'INTERN'; Ten = 'Thực tập'; KinhNghiem = 0 },
    @{ Ma = 'JUNIOR'; Ten = 'Junior'; KinhNghiem = 1 },
    @{ Ma = 'MID'; Ten = 'Middle'; KinhNghiem = 2 },
    @{ Ma = 'SENIOR'; Ten = 'Senior'; KinhNghiem = 4 }
)
$hinhThuc = @('FULLTIME', 'FULLTIME', 'REMOTE', 'FULLTIME', 'PARTTIME')
$diaDiem = @('TP. Hồ Chí Minh', 'Hà Nội', 'Đà Nẵng')
$tenCongTy = @('SeedSoft Việt Nam', 'SeedData JSC', 'SeedCloud Solutions', 'SeedTech Labs', 'SeedDigital', 'SeedWorks')
$hanNop = (Get-Date).AddDays(45).ToString('yyyy-MM-dd')

# ---------- buoc 3: tao tin + gui duyet ----------
$tatCaJobId = @()
$loi = @()
$soTao = 0

for ($e = 0; $e -lt $EmployerCount; $e++) {
    $email = ('ntd{0:d2}@test.local' -f ($e + 1))
    $cty = $tenCongTy[$e % $tenCongTy.Count]

    $reg = Invoke-Api -Method POST -Path '/auth/register' -Body ([ordered]@{
            email           = $email
            password        = $Password
            confirmPassword = $Password
            role            = 'EMPLOYER'
            consent         = $true
        })
    if ($reg.Status -eq 201 -or $reg.Status -eq 200) {
        $token = Get-VerifyToken -Email $email
        if (-not $token) { $loi += ($email + ': khong thay token xac thuc'); continue }
        $verify = Invoke-Api -Method GET -Path ('/auth/verify-email?token=' + $token)
        if ($verify.Status -ne 200) { $loi += ($email + ': xac thuc loi ' + $verify.Status); continue }
        Write-Host ('[' + $email + '] dang ky moi, da xac thuc email')
    }
    elseif ($reg.Status -eq 409) {
        Write-Host ('[' + $email + '] da co tai khoan, dung lai')
    }
    else {
        $loi += ($email + ': dang ky loi ' + $reg.Status + ' ' + (Get-ThongDiep $reg)); continue
    }

    Start-Sleep -Seconds $LoginGapSeconds
    $jwt = Invoke-DangNhap -Email $email -MatKhau $Password

    $hoSo = Invoke-Api -Method PUT -Path '/employers/me/company' -Token $jwt -Body ([ordered]@{
            name        = $cty
            website     = 'https://' + ($cty -replace '[^a-zA-Z]', '').ToLower() + '.example.com'
            address     = 'Quận 1, TP. Hồ Chí Minh'
            description = ($cty + ' là công ty công nghệ, chuyên phát triển sản phẩm số cho khách hàng trong và ngoài nước.')
            industryId  = $nganhCntt.categoryId
            companySize = '50-200'
        })
    if ($hoSo.Status -ne 201 -and $hoSo.Status -ne 200) {
        $loi += ($email + ': tao ho so cong ty loi ' + $hoSo.Status + ' ' + (Get-ThongDiep $hoSo)); continue
    }

    $dsTin = Invoke-Api -Method GET -Path '/employers/me/jobs?size=100' -Token $jwt
    $dsObj = Convert-JsonOrNull $dsTin.Body
    $daCo = 0
    if ($dsObj -and $dsObj.totalItems) { $daCo = [int]$dsObj.totalItems }
    if ($daCo -ge $JobsPerEmployer) {
        Write-Host ('[' + $email + '] da co ' + $daCo + ' tin, bo qua tao moi')
        continue
    }

    for ($j = $daCo; $j -lt $JobsPerEmployer; $j++) {
        $chiSo = ($e * $JobsPerEmployer) + $j
        $nhom = $nhomViec[$chiSo % $nhomViec.Count]
        $lanBien = [math]::Floor($chiSo / $nhomViec.Count)
        $bac = $bacViec[($chiSo + $lanBien) % $bacViec.Count]
        $soKyNang = 3 + ($chiSo % 2)
        $dsKyNang = Get-KyNangTheoNhom -TatCa $kyNang -Khoa $nhom.Khoa -SoLuong $soKyNang -Lech $lanBien
        $tenKyNang = ($dsKyNang | ForEach-Object { $_.name }) -join ', '
        $tieuDe = ($nhom.Ten + ' (' + $bac.Ten + ')')
        $noiLam = $diaDiem[$chiSo % $diaDiem.Count]
        $luongMin = 10000000 + ($chiSo * 500000)
        $luongMax = $luongMin + 10000000

        $moTa = @(
            ($cty + ' tuyển ' + $tieuDe + ' làm việc tại ' + $noiLam + '.')
            'Mô tả công việc: tham gia phát triển và vận hành sản phẩm, phối hợp với các nhóm liên quan, hoàn thành mục tiêu đề ra.'
            ('Yêu cầu chính: ' + $tenKyNang + '.')
            ('Kinh nghiệm tối thiểu ' + $bac.KinhNghiem + ' năm.')
            'Quyền lợi: lương cạnh tranh, bảo hiểm đầy đủ, cơ hội học hỏi và thăng tiến.'
        ) -join ' '

        $tao = Invoke-Api -Method POST -Path '/employers/me/jobs' -Token $jwt -Body ([ordered]@{
                title          = $tieuDe
                description    = $moTa
                requiredSkills = $tenKyNang
                minExperience  = $bac.KinhNghiem
                jobLevel       = $bac.Ma
                location       = $noiLam
                salaryMin      = $luongMin
                salaryMax      = $luongMax
                workType       = $hinhThuc[$chiSo % $hinhThuc.Count]
                deadline       = $hanNop
                industryId     = $nganhCntt.categoryId
                skills         = @($dsKyNang | ForEach-Object { [ordered]@{ categoryId = $_.categoryId; weight = 2 } })
            })
        if ($tao.Status -ne 201) {
            $loi += ($email + ': tao tin loi ' + $tao.Status + ' ' + (Get-ThongDiep $tao)); continue
        }
        $jobId = (Convert-JsonOrNull $tao.Body).jobId
        $tatCaJobId += $jobId
        $soTao++

        $gui = Invoke-Api -Method POST -Path ('/employers/me/jobs/' + $jobId + '/submit') -Token $jwt
        if ($gui.Status -ne 200) { $loi += ('job ' + $jobId + ': gui duyet loi ' + $gui.Status + ' ' + (Get-ThongDiep $gui)); continue }
        Write-Host ('[' + $email + '] tin ' + $jobId + ' | ' + $tieuDe + ' | ' + $tenKyNang)
    }
}

Write-Host ('Da tao ' + $soTao + ' tin nhap va gui duyet')

# ---------- buoc 4: admin duyet tin ----------
if (-not $adminPass) { throw 'Thieu ADMIN_PASSWORD trong .env, khong duyet duoc tin.' }
Start-Sleep -Seconds $LoginGapSeconds
$adminJwt = Invoke-DangNhap -Email $adminEmail -MatKhau $adminPass
$soDuyet = 0
foreach ($jobId in $tatCaJobId) {
    $duyet = Invoke-Api -Method POST -Path ('/admin/jobs/' + $jobId + '/approve') -Token $adminJwt -Body ([ordered]@{ deadline = $hanNop })
    if ($duyet.Status -eq 200 -or $duyet.Status -eq 201) { $soDuyet++ }
    else { $loi += ('job ' + $jobId + ': duyet loi ' + $duyet.Status + ' ' + (Get-ThongDiep $duyet)) }
}
Write-Host ('Admin da duyet ' + $soDuyet + ' tin')

# ---------- buoc 5: cho AI phan tich tin (sinh vector) ----------
$coVector = 0
if ($tatCaJobId.Count -gt 0 -and (Test-Path $psql)) {
    $env:PGPASSWORD = $dbPass
    $dsId = ($tatCaJobId -join ',')
    $deadline = (Get-Date).AddSeconds($VectorTimeoutSeconds)
    $coVector = 0
    while ((Get-Date) -lt $deadline) {
        $coVector = [int]((& $psql -h localhost -U $dbUser -d $dbName -t -A -c "select count(*) from embedding where job_id in ($dsId)") -join '').Trim()
        Write-Host ('Vector tin: ' + $coVector + '/' + $tatCaJobId.Count)
        if ($coVector -ge $tatCaJobId.Count) { break }
        Start-Sleep -Seconds 10
    }
}
else {
    Write-Host 'Bo qua buoc cho vector (khong co job nao hoac khong thay psql).'
}

# ---------- buoc 6: do lai so goi y cua 27 ung vien thu ----------
if (-not $SkipMeasure) {
    Write-Host ''
    Write-Host 'Do lai so goi y cua 27 ung vien thu cv01..cv27'
    $tong = 0
    $dong = @()
    for ($i = 1; $i -le 27; $i++) {
        $email = ('cv{0:d2}@test.local' -f $i)
        Start-Sleep -Seconds $LoginGapSeconds
        $login = Invoke-Api -Method POST -Path '/auth/login' -Body ([ordered]@{ email = $email; password = $Password })
        if ($login.Status -ne 200) { Write-Host ('[' + $i + '] ' + $email + ' dang nhap loi ' + $login.Status); continue }
        $jwt = (Convert-JsonOrNull $login.Body).accessToken
        $reco = Invoke-Api -Method GET -Path '/candidates/me/recommendations?limit=10' -Token $jwt
        $obj = Convert-JsonOrNull $reco.Body
        $items = @()
        if ($obj -and $obj.PSObject.Properties.Name -contains 'items') { $items = @($obj.items) }
        $diem = @($items | ForEach-Object { [double]$_.score })
        $cao = if ($diem.Count -gt 0) { ($diem | Measure-Object -Maximum).Maximum } else { 0 }
        $tong += $items.Count
        $dong += [pscustomobject]@{ So = $i; Email = $email; GoiY = $items.Count; DiemCao = [math]::Round($cao, 2) }
        Write-Host ('[' + $i + '/27] ' + $email + ' | goi y ' + $items.Count + ' | diem cao nhat ' + [math]::Round($cao, 2))
    }
    $coGoiY = @($dong | Where-Object { $_.GoiY -gt 0 }).Count
    Write-Host ''
    Write-Host ('Tong goi y: ' + $tong + ' | trung binh ' + [math]::Round($tong / 27.0, 2) + '/ho so | ho so co goi y: ' + $coGoiY + '/27')
}

# ---------- tong ket ----------
Write-Host ''
Write-Host '=== Tong ket ==='
Write-Host ('Tin tao moi: ' + $soTao + ' | da duyet: ' + $soDuyet + ' | vector: ' + $coVector)
if ($loi.Count -gt 0) {
    Write-Host ('Loi (' + $loi.Count + '):')
    $loi | ForEach-Object { Write-Host ('  - ' + $_) }
}
else {
    Write-Host 'Khong co loi.'
}

Remove-Item $workDir -Recurse -Force -ErrorAction SilentlyContinue

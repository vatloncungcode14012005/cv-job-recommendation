-- ============================================================
-- NẠP LẠI (Restore) migration V2__seed_danh_muc.sql gốc
--
-- Lý do: bản cũ bị tràn ";\n;\n;\n\n" ở cuối → đăng ký V3 có thể chạy thành công
-- mà không truy vấn được danh_muc. File này dùng để nạp lại dữ liệu
-- seed một lần cho CSDL local/thử nghiệm và làm cơ sở cho các check
-- nghiệp vụ phụ thuộc danh_muc in database (V2__*_check.sql) của M21.
-- ============================================================

-- =============================================================================
-- M49 - Seed danh muc nganh nghe/ky nang
-- Nguon: docs/03-san-pham/roadmap.md (M49), docs/02-ky-thuat/architecture.md §5, §9
-- Chay tu dong bang Flyway sau V1__khoi_tao_luoc_do.sql.
-- Idempotent: chi them ban ghi chua ton tai (theo type + ten).
-- Tai khoan admin seed: xem V3__seed_tai_khoan_admin.sql.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Danh muc nganh nghe (type = INDUSTRY)
-- -----------------------------------------------------------------------------
WITH seed (type, name, aliases) AS (
    VALUES
        ('INDUSTRY'::loai_danh_muc, 'Công nghệ thông tin', '["IT", "CNTT", "Information Technology", "Tin học", "Phần mềm"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Kinh doanh và bán hàng', '["Kinh doanh", "Bán hàng", "Sales", "Business Development"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Marketing và truyền thông', '["Marketing", "Truyền thông", "Communications", "PR"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Tài chính và kế toán', '["Tài chính", "Kế toán", "Finance", "Accounting"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Ngân hàng và bảo hiểm', '["Ngân hàng", "Bảo hiểm", "Banking", "Insurance"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Nhân sự và tuyển dụng', '["Nhân sự", "Tuyển dụng", "HR", "Human Resources", "Recruitment"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Thiết kế và đồ họa', '["Thiết kế", "Đồ họa", "Design", "Graphic Design"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Giáo dục và đào tạo', '["Giáo dục", "Đào tạo", "Education", "Training", "Giảng dạy"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Y tế và chăm sóc sức khỏe', '["Y tế", "Sức khỏe", "Healthcare", "Medical"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Sản xuất và cơ khí', '["Sản xuất", "Cơ khí", "Manufacturing", "Mechanical"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Logistics và vận tải', '["Logistics", "Vận tải", "Supply Chain", "Chuỗi cung ứng"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Dịch vụ khách hàng', '["CSKH", "Chăm sóc khách hàng", "Customer Service", "Customer Support"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Bất động sản', '["BĐS", "Real Estate", "Property"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Du lịch, nhà hàng và khách sạn', '["Du lịch", "Nhà hàng", "Khách sạn", "Hospitality", "Tourism", "Hotel"]'::jsonb),
        ('INDUSTRY'::loai_danh_muc, 'Xây dựng và kiến trúc', '["Xây dựng", "Kiến trúc", "Construction", "Architecture"]'::jsonb)
)
INSERT INTO danh_muc (type, name, aliases)
SELECT s.type, s.name, s.aliases
FROM seed s
WHERE NOT EXISTS (
    SELECT 1 FROM danh_muc d
    WHERE d.type = s.type AND lower(d.name) = lower(s.name)
);

-- -----------------------------------------------------------------------------
-- 2. Danh muc ky nang (type = SKILL)
-- -----------------------------------------------------------------------------
WITH seed (type, name, aliases) AS (
    VALUES
        -- Ngon ngu lap trinh
        ('SKILL'::loai_danh_muc, 'Java', '["Java SE", "Java EE", "Java Core"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Python', '["Py"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'JavaScript', '["JS", "ES6", "ECMAScript"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'TypeScript', '["TS"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'C#', '["C Sharp", "CSharp", "C# .NET"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'PHP', '["PHP 8"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Go', '["Golang"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'C/C++', '["C", "C++"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Kotlin', '["Kotlin JVM"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Swift', '["Swift iOS"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Ruby', '["Ruby on Rails", "Rails"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'SQL', '["Structured Query Language", "Truy vấn SQL"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'HTML/CSS', '["HTML", "CSS", "HTML5", "CSS3"]'::jsonb),

        -- Framework / thu vien
        ('SKILL'::loai_danh_muc, 'Spring Boot', '["Spring", "Spring MVC", "Spring Framework"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'React', '["ReactJS", "React.js"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Angular', '["AngularJS", "Angular 2+"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Vue.js', '["Vue", "VueJS"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Node.js', '["Node", "NodeJS"]'::jsonb),
        ('SKILL'::loai_danh_muc, '.NET', '["dotNET Core", "ASP.NET", "Dotnet"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Django', '["Django REST Framework", "DRF"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Flask', '["Flask API"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'FastAPI', '["Fast API"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Laravel', '["Laravel PHP"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Next.js', '["NextJS"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Express.js', '["Express", "ExpressJS"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Bootstrap', '["Bootstrap 5"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Tailwind CSS', '["Tailwind"]'::jsonb),

        -- Co so du lieu
        ('SKILL'::loai_danh_muc, 'PostgreSQL', '["Postgres", "Postgre SQL", "PG"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'MySQL', '["MariaDB"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'SQL Server', '["MSSQL", "Microsoft SQL Server"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'MongoDB', '["Mongo"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Redis', '["Redis Cache"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Oracle Database', '["Oracle"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'SQLite', '["SQLite3"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Elasticsearch', '["Elastic Search", "ELK"]'::jsonb),

        -- Du lieu / AI
        ('SKILL'::loai_danh_muc, 'Machine Learning', '["ML", "Học máy"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Deep Learning', '["DL", "Học sâu"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'NLP', '["Natural Language Processing", "Xử lý ngôn ngữ tự nhiên"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Computer Vision', '["Thị giác máy tính"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'TensorFlow', '["TF"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'PyTorch', '["Torch"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'scikit-learn', '["sklearn", "Scikit Learn"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Pandas', '["Python Pandas"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'NumPy', '["Numpy"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Power BI', '["PowerBI"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Tableau', '["Tableau Desktop"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Apache Spark', '["Spark"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Data Analysis', '["Phân tích dữ liệu"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Data Engineering', '["Kỹ thuật dữ liệu"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Big Data', '["Dữ liệu lớn"]'::jsonb),

        -- DevOps / Cloud
        ('SKILL'::loai_danh_muc, 'AWS', '["Amazon Web Services"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Azure', '["Microsoft Azure"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Google Cloud', '["GCP", "Google Cloud Platform"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Docker', '["Container"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Kubernetes', '["K8s"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'CI/CD', '["CI CD", "Continuous Integration", "Continuous Delivery"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Jenkins', '["Jenkins CI"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Git', '["GitHub", "GitLab", "Version Control"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Linux', '["Ubuntu", "CentOS"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Terraform', '["IaC"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Nginx', '["NginX"]'::jsonb),

        -- Di dong
        ('SKILL'::loai_danh_muc, 'Android', '["Android SDK"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'iOS', '["iOS Development"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'React Native', '["RN"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Flutter', '["Dart"]'::jsonb),

        -- Kiem thu
        ('SKILL'::loai_danh_muc, 'Unit Testing', '["Kiểm thử đơn vị"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Selenium', '["Selenium WebDriver"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'JUnit', '["JUnit 5"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'API Testing', '["Kiểm thử API", "Postman"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Manual Testing', '["Kiểm thử thủ công", "QA"]'::jsonb),

        -- Thiet ke
        ('SKILL'::loai_danh_muc, 'UI/UX Design', '["UI UX", "UX/UI", "Thiết kế giao diện"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Figma', '["Figma Design"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Adobe Photoshop', '["Photoshop"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Adobe Illustrator', '["Illustrator"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Adobe XD', '["XD"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Sketch', '["Sketch App"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Video Editing', '["Dựng phim", "Edit Video"]'::jsonb),

        -- Marketing
        ('SKILL'::loai_danh_muc, 'SEO', '["Search Engine Optimization"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Google Ads', '["Google AdWords", "AdWords"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Facebook Ads', '["Meta Ads", "FB Ads"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Content Marketing', '["Content", "Marketing nội dung"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Social Media Marketing', '["SMM", "Mạng xã hội"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Email Marketing', '["Email Automation"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Google Analytics', '["GA4", "GA"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Copywriting', '["Viết content", "Viết quảng cáo"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Branding', '["Xây dựng thương hiệu"]'::jsonb),

        -- Nghiep vu / ky nang mem
        ('SKILL'::loai_danh_muc, 'Sales', '["Bán hàng", "Kinh doanh"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Negotiation', '["Đàm phán", "Thương lượng"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Customer Service', '["Chăm sóc khách hàng", "CSKH"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Project Management', '["Quản lý dự án", "PM"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Agile/Scrum', '["Agile", "Scrum"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Business Analysis', '["Phân tích nghiệp vụ", "BA"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Accounting', '["Kế toán"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Financial Analysis', '["Phân tích tài chính"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Recruitment', '["Tuyển dụng"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Human Resource Management', '["Quản trị nhân sự", "HRM"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Communication', '["Giao tiếp", "Kỹ năng giao tiếp"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Teamwork', '["Làm việc nhóm", "Team work"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Problem Solving', '["Giải quyết vấn đề"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Time Management', '["Quản lý thời gian"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Leadership', '["Lãnh đạo", "Quản lý đội nhóm"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'English', '["Tiếng Anh", "IELTS", "TOEIC"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Japanese', '["Tiếng Nhật", "JLPT"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Chinese', '["Tiếng Trung", "HSK"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Microsoft Excel', '["Excel"]'::jsonb),
        ('SKILL'::loai_danh_muc, 'Microsoft Office', '["Office", "Word", "PowerPoint"]'::jsonb)
)
INSERT INTO danh_muc (type, name, aliases)
SELECT s.type, s.name, s.aliases
FROM seed s
WHERE NOT EXISTS (
    SELECT 1 FROM danh_muc d
    WHERE d.type = s.type AND lower(d.name) = lower(s.name)
);

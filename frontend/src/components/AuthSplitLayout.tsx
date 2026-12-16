import { useState } from 'react';
import type { InputHTMLAttributes, ReactNode } from 'react';
import {
  Briefcase,
  CheckCircle2,
  Eye,
  EyeOff,
  FileText,
  MapPin,
  Sparkles,
} from 'lucide-react';

export function PasswordInput({
  className = '',
  ...props
}: Omit<InputHTMLAttributes<HTMLInputElement>, 'type'>) {
  const [visible, setVisible] = useState(false);

  return (
    <div className="relative">
      <input
        {...props}
        type={visible ? 'text' : 'password'}
        className={`ui-input py-2.5 pl-3.5 pr-11 text-sm ${className}`}
      />
      <button
        type="button"
        onClick={() => setVisible((prev) => !prev)}
        aria-label={visible ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
        title={visible ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
        className="absolute right-2.5 top-1/2 flex h-8 w-8 -translate-y-1/2 items-center justify-center rounded-lg text-[#7F7996] hover:bg-[#F4F1FF] hover:text-[#6D4AFF]"
      >
        {visible ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
      </button>
    </div>
  );
}

export function AuthSplitLayout({
  children,
  badgeText = 'Nền tảng Tuyển dụng AI',
}: {
  children: ReactNode;
  badgeText?: string;
}) {
  return (
    <div className="mx-auto flex w-full max-w-6xl flex-1 items-center justify-center px-4 py-6 sm:px-6 lg:px-8 lg:py-10">
      <div className="grid w-full overflow-hidden rounded-[28px] border border-[#EAE6F7] bg-white shadow-[0_20px_60px_-20px_rgba(28,16,66,0.12)] lg:grid-cols-12">
        {/* Left Visual Showcase Panel (inspired by reference image 2, unified with Violet system) */}
        <div className="relative hidden flex-col justify-between overflow-hidden bg-gradient-to-br from-[#F3EFFF] via-[#EDE7FF] to-[#E4DBFF] p-8 lg:col-span-6 lg:flex xl:p-10">
          {/* Decorative soft glows */}
          <div className="pointer-events-none absolute -left-16 -top-16 h-56 w-56 rounded-full bg-[#8866FF]/20 blur-3xl" />
          <div className="pointer-events-none absolute -bottom-20 -right-12 h-64 w-64 rounded-full bg-[#6D4AFF]/20 blur-3xl" />

          {/* Top badge */}
          <div className="relative z-10 flex items-center gap-2">
            <span className="inline-flex items-center gap-1.5 rounded-full border border-[#D7CCFF] bg-white/85 px-3 py-1 text-xs font-semibold text-[#5B35F5] shadow-xs backdrop-blur-xs">
              <Sparkles className="h-3.5 w-3.5" />
              {badgeText}
            </span>
          </div>

          {/* Layered floating preview cards */}
          <div className="relative z-10 my-8 flex min-h-[340px] items-center justify-center">
            {/* Back Card: CV Profile Summary */}
            <div className="absolute bottom-2 left-0 w-[265px] rounded-2xl border border-white/80 bg-white/95 p-4 shadow-xl shadow-[#2A166B]/10 backdrop-blur-xs">
              <div className="flex items-center justify-between">
                <span className="inline-flex items-center gap-1.5 rounded-full bg-[#F4F1FF] px-2.5 py-0.5 text-[11px] font-semibold text-[#5B35F5]">
                  <FileText className="h-3 w-3" />
                  Hồ sơ CV AI
                </span>
                <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-emerald-600">
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  Sẵn sàng
                </span>
              </div>
              <div className="mt-3">
                <p className="text-sm font-bold text-[#17112B]">CV Product &amp; Frontend</p>
                <p className="mt-0.5 text-xs text-[#7F7996]">Trích xuất tự động từ PDF</p>
              </div>
              <div className="mt-3 flex flex-wrap gap-1.5">
                {['React', 'TypeScript', 'UI/UX', 'Tailwind'].map((skill) => (
                  <span
                    key={skill}
                    className="rounded-lg bg-[#F6F5FB] px-2 py-0.5 text-[11px] font-medium text-[#4E4866]"
                  >
                    {skill}
                  </span>
                ))}
              </div>
              <div className="mt-3.5 flex items-center justify-between border-t border-[#F0ECF9] pt-2.5 text-[11px] text-[#7F7996]">
                <span>12 kỹ năng khớp</span>
                <span className="font-bold text-[#6D4AFF]">Top 5% ứng viên</span>
              </div>
            </div>

            {/* Front Card: Top AI Matched Job */}
            <div className="relative z-10 ml-auto mb-10 w-[290px] overflow-hidden rounded-2xl border border-white bg-white shadow-2xl shadow-[#2A166B]/15">
              <div className="relative bg-gradient-to-br from-[#7B54FF] via-[#6D4AFF] to-[#4A28CC] p-4 text-white">
                <div className="pointer-events-none absolute -right-4 -top-4 h-20 w-20 rounded-full bg-white/15 blur-xl" />
                <div className="relative flex items-center justify-between">
                  <span className="rounded-full bg-white/20 px-2.5 py-0.5 text-[11px] font-semibold backdrop-blur-xs">
                    Gợi ý phù hợp nhất
                  </span>
                  <span className="rounded-full bg-emerald-400/25 px-2 py-0.5 text-xs font-extrabold text-emerald-100 ring-1 ring-emerald-300/40">
                    96% khớp
                  </span>
                </div>
                <div className="relative mt-4 flex items-center gap-2.5">
                  <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-white/20 backdrop-blur-xs">
                    <Briefcase className="h-5 w-5 text-white" />
                  </span>
                  <div>
                    <p className="text-sm font-bold leading-snug">Senior Frontend Engineer</p>
                    <p className="text-xs text-white/80">Fintech Innovation Labs</p>
                  </div>
                </div>
              </div>

              <div className="p-4">
                <p className="text-xs leading-relaxed text-[#5E5878]">
                  Phù hợp cao với kinh nghiệm React, TypeScript và xây dựng hệ thống thiết kế hiện đại.
                </p>
                <div className="mt-3 flex items-center gap-3 text-[11px] text-[#7F7996]">
                  <span className="inline-flex items-center gap-1">
                    <MapPin className="h-3.5 w-3.5 text-[#6D4AFF]" />
                    TP. Hồ Chí Minh
                  </span>
                  <span>·</span>
                  <span>Toàn thời gian</span>
                </div>
                <div className="mt-4 flex items-center justify-between border-t border-[#F0ECF9] pt-3">
                  <div>
                    <span className="block text-[10px] font-medium uppercase tracking-wide text-[#8F89A6]">
                      Mức lương
                    </span>
                    <span className="text-sm font-extrabold text-[#17112B]">25 - 38 triệu</span>
                  </div>
                  <span className="rounded-xl bg-[#170E30] px-3.5 py-1.5 text-xs font-semibold text-white">
                    Ứng tuyển ngay
                  </span>
                </div>
              </div>
            </div>
          </div>

          {/* Bottom caption */}
          <div className="relative z-10">
            <h2 className="text-lg font-extrabold tracking-tight text-[#17112B]">
              Kết nối đúng năng lực, đúng cơ hội
            </h2>
            <p className="mt-1 text-xs leading-relaxed text-[#5E5878]">
              Phân tích CV thông minh bằng AI giúp ứng viên tìm việc nhanh hơn và nhà tuyển dụng
              chọn lọc nhân sự chính xác hơn.
            </p>
          </div>
        </div>

        {/* Right Form Panel */}
        <div className="flex flex-col justify-center p-6 sm:p-10 lg:col-span-6 xl:p-12">
          <div className="mx-auto w-full max-w-md">{children}</div>
        </div>
      </div>
    </div>
  );
}


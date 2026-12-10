export const UI_MESSAGES = {
  MSG_01: 'Chỉ nhận tệp PDF hoặc DOCX, dung lượng tối đa 5 MB.',
  MSG_02: 'Không đọc được văn bản trong CV. Vui lòng nhập tay thông tin.',
  MSG_03: 'CV không thuộc tiếng Việt hoặc tiếng Anh nên chưa hỗ trợ trích xuất.',
  MSG_04: 'Tệp này đã được tải lên trước đó. Bạn có muốn thay bản cũ?',
  MSG_05: 'Bạn đã có 5 CV. Hãy xóa bớt trước khi thêm CV mới.',
  MSG_06: 'Bạn cần xác nhận hồ sơ để nhận gợi ý phù hợp.',
  MSG_08: 'Bạn đã ứng tuyển tin này.',
  MSG_09: 'Tin đã đóng nên không thể ứng tuyển.',
  MSG_10: 'Vui lòng nhập chức danh, mô tả và ít nhất một yêu cầu kỹ năng.',
  MSG_12: 'Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên.',
  MSG_13: 'Ứng viên đã xóa tệp CV này. Hồ sơ ứng tuyển và dữ liệu trích xuất vẫn được giữ.',
  MSG_14: 'Vui lòng đồng ý xử lý dữ liệu cá nhân trước khi đăng ký.',
  MSG_15: 'Email này đã được đăng ký. Hãy đăng nhập hoặc dùng chức năng quên mật khẩu.',
} as const;

export function formatMsg07(suggestedSkills: string[]): string {
  if (suggestedSkills.length === 0) {
    return 'Chưa có tin đạt 50% phù hợp.';
  }
  return `Chưa có tin đạt 50% phù hợp. Gợi ý bổ sung kỹ năng: ${suggestedSkills.join(', ')}.`;
}

export function formatMsg11(reason: string): string {
  return `Tin bị từ chối. Lý do: ${reason}`;
}

const ERROR_CODE_MAP: Record<string, string> = {
  CV_INVALID_FILE_TYPE: UI_MESSAGES.MSG_01,
  CV_FILE_TOO_LARGE: UI_MESSAGES.MSG_01,
  CV_FILE_TYPE_UNSUPPORTED: UI_MESSAGES.MSG_01,
  CV_FILE_INVALID: UI_MESSAGES.MSG_01,
  CV_EMPTY_FILE: UI_MESSAGES.MSG_01,
  CV_UNREADABLE_FILE: UI_MESSAGES.MSG_01,

  CV_EXTRACT_EMPTY: UI_MESSAGES.MSG_02,
  CV_EXTRACT_FAILED: UI_MESSAGES.MSG_02,
  CV_EXTRACTION_FAILED: UI_MESSAGES.MSG_02,

  CV_UNSUPPORTED_LANGUAGE: UI_MESSAGES.MSG_03,

  CV_DUPLICATE: UI_MESSAGES.MSG_04,
  CV_DUPLICATE_FILE: UI_MESSAGES.MSG_04,

  CV_LIMIT_REACHED: UI_MESSAGES.MSG_05,

  PROFILE_NOT_CONFIRMED: UI_MESSAGES.MSG_06,

  UNG_TUYEN_ALREADY_APPLIED: UI_MESSAGES.MSG_08,
  APPLICATION_ALREADY_EXISTS: UI_MESSAGES.MSG_08,

  TIN_NOT_OPEN: UI_MESSAGES.MSG_09,
  JOB_CLOSED: UI_MESSAGES.MSG_09,
  JOB_NOT_APPROVED: UI_MESSAGES.MSG_09,

  TIN_SKILL_REQUIRED: UI_MESSAGES.MSG_10,
  TIN_REQUIRED_FIELDS: UI_MESSAGES.MSG_10,

  TIN_REJECT_REASON_REQUIRED: 'Vui lòng nhập lý do từ chối.',
  REJECT_REASON_REQUIRED: 'Vui lòng nhập lý do từ chối.',

  AUTH_ACCOUNT_LOCKED: UI_MESSAGES.MSG_12,

  CV_FILE_PURGED: UI_MESSAGES.MSG_13,

  AUTH_CONSENT_REQUIRED: UI_MESSAGES.MSG_14,

  AUTH_EMAIL_ALREADY_EXISTS: UI_MESSAGES.MSG_15,

  AUTH_EMAIL_NOT_VERIFIED: 'Vui lòng xác thực email trước khi đăng nhập.',
  AUTH_INVALID_CREDENTIALS: 'Email hoặc mật khẩu không đúng.',
  AUTH_WRONG_CURRENT_PASSWORD: 'Mật khẩu hiện tại không đúng.',
  AUTH_PASSWORD_MISMATCH: 'Mật khẩu nhập lại không khớp.',
  AUTH_INVALID_VERIFY_TOKEN: 'Liên kết xác thực không hợp lệ.',
  AUTH_VERIFY_TOKEN_EXPIRED: 'Liên kết xác thực đã hết hạn. Vui lòng yêu cầu gửi lại email.',
  AUTH_INVALID_RESET_TOKEN: 'Liên kết đặt lại mật khẩu không hợp lệ.',
  AUTH_RESET_TOKEN_EXPIRED: 'Liên kết đặt lại mật khẩu đã hết hạn. Vui lòng gửi yêu cầu mới.',
  AUTH_CANNOT_LOCK_OWN_ACCOUNT: 'Bạn không thể khóa tài khoản của chính mình.',
  AUTH_FORBIDDEN: 'Bạn không có quyền thực hiện thao tác này.',
  FORBIDDEN_ROLE: 'Bạn không có quyền thực hiện thao tác này.',
  AUTH_UNAUTHORIZED: 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.',
  PROFILE_HIDDEN: 'Ứng viên không chia sẻ hồ sơ.',
  UNG_TUYEN_INVALID_STATUS: 'Không thể chuyển sang trạng thái này.',
  UNG_TUYEN_NOT_WITHDRAWABLE: 'Hồ sơ đã kết thúc nên không thể rút.',
  CV_REQUIRED: 'Bạn cần tải lên ít nhất một CV trước khi xác nhận hồ sơ.',
  HOSO_EMPTY_SKILLS: 'Cần ít nhất một kỹ năng để tính điểm phù hợp.',
  TIN_COMPANY_REQUIRED: 'Vui lòng hoàn thiện hồ sơ công ty trước khi tiếp tục.',
  RATE_LIMITED: 'Bạn thao tác quá nhanh. Vui lòng thử lại sau ít phút.',
};

export function mapErrorCodeToMessage(code?: string | null, fallbackMessage?: string | null): string {
  if (code && ERROR_CODE_MAP[code]) {
    return ERROR_CODE_MAP[code];
  }
  if (fallbackMessage && fallbackMessage.trim().length > 0) {
    return fallbackMessage;
  }
  return 'Đã xảy ra lỗi. Vui lòng thử lại sau.';
}


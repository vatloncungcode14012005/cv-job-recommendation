export type Role = 'CANDIDATE' | 'EMPLOYER' | 'ADMIN';
export type AccountStatus = 'UNVERIFIED' | 'ACTIVE' | 'LOCKED';
export type ProfileStatus = 'NO_CV' | 'PENDING_CONFIRM' | 'CONFIRMED';
export type ExtractionStatus = 'PENDING' | 'DONE' | 'FAILED';
export type CvFileType = 'PDF' | 'DOCX';
export type SkillSource = 'EXTRACTED' | 'MANUAL';
export type WorkType = 'FULLTIME' | 'PARTTIME' | 'REMOTE' | 'INTERNSHIP';
export type JobLevel = 'INTERN' | 'JUNIOR' | 'MID' | 'SENIOR' | 'LEAD';
export type JobStatus = 'DRAFT' | 'PENDING' | 'APPROVED' | 'REJECTED' | 'CLOSED';
export type ApplicationStatus =
  | 'SUBMITTED'
  | 'VIEWED'
  | 'INTERVIEW'
  | 'HIRED'
  | 'REJECTED'
  | 'WITHDRAWN';
export type FeedbackAction = 'VIEW' | 'SAVE' | 'UNSAVE' | 'APPLY' | 'SKIP';
export type CategoryType = 'INDUSTRY' | 'SKILL';

export interface FieldErrorDetail {
  field: string;
  message: string;
}

export interface ApiErrorPayload {
  error: {
    code: string;
    message: string;
    details?: FieldErrorDetail[];
  };
  traceId?: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface MessageResponse {
  message: string;
}

// --- Auth ---

export interface RegisterRequest {
  email: string;
  password: string;
  confirmPassword: string;
  role: 'CANDIDATE' | 'EMPLOYER';
  consent: boolean;
}

export interface RegisterResponse {
  accountId: number;
  email: string;
  role: Role;
  status: AccountStatus;
  message: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface TokenResponse {
  accountId: number;
  email: string;
  role: Role;
  status: AccountStatus;
  tokenType: string;
  accessToken: string;
  accessTokenExpiresInSeconds: number;
  refreshToken: string;
  refreshTokenExpiresInSeconds: number;
}

export interface CurrentUserResponse {
  accountId: number;
  email: string;
  role: Role;
  status: AccountStatus;
}

export interface VerifyEmailResponse {
  accountId: number;
  email: string;
  status: AccountStatus;
  message: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}

export interface ResetPasswordRequest {
  token: string;
  newPassword: string;
  confirmPassword: string;
}

// --- Candidate Profile & CV ---

export interface HoSoResponse {
  profileId: number;
  accountId: number;
  fullName: string;
  email: string;
  phone: string | null;
  location: string | null;
  desiredPosition: string | null;
  desiredSalaryMin: number | null;
  desiredSalaryMax: number | null;
  workType: WorkType | null;
  visibilityFlag: boolean;
  profileStatus: ProfileStatus;
  updatedAt: string;
}

export interface ProfileCreateRequest {
  fullName: string;
  email?: string | null;
  phone?: string | null;
  location?: string | null;
  desiredSalaryMin?: number | null;
  desiredSalaryMax?: number | null;
  desiredPosition?: string | null;
  workType?: WorkType | null;
}

export interface ProfileUpdateRequest extends ProfileCreateRequest {
  visibilityFlag?: boolean | null;
}

export interface CvResponse {
  cvId: number;
  fileName: string;
  fileType: CvFileType;
  fileSizeKb: number | null;
  isPrimary: boolean;
  extractionStatus: ExtractionStatus;
  uploadedAt: string;
}

export interface SkillItemRequest {
  name: string;
  level: number | null;
}

export interface SkillResponse {
  skillId: number;
  name: string;
  level: number | null;
  source: SkillSource;
}

export interface ExperienceItemRequest {
  title: string;
  company: string | null;
  startDate: string;
  endDate: string | null;
  description: string | null;
}

export interface ExperienceResponse {
  expId: number;
  title: string;
  company: string | null;
  startDate: string;
  endDate: string | null;
  description: string | null;
}

export interface EducationItemRequest {
  school: string;
  major: string | null;
  degree: string | null;
  startDate: string | null;
  endDate: string | null;
}

export interface EducationResponse {
  eduId: number;
  school: string;
  major: string | null;
  degree: string | null;
  startDate: string | null;
  endDate: string | null;
}

export interface CvExtractionResponse {
  cvId: number;
  extractionStatus: ExtractionStatus;
  extractedText: string | null;
  errorCode: string | null;
  errorMessage: string | null;
  desiredPosition: string | null;
  skills: SkillResponse[];
  experiences: ExperienceResponse[];
  educations: EducationResponse[];
  updatedAt: string;
}

export interface ProfileConfirmScreenResponse {
  profileId: number;
  fullName: string;
  desiredPosition: string | null;
  location: string | null;
  profileStatus: ProfileStatus;
  primaryCvId: number | null;
  primaryCvName: string | null;
  primaryCvExtractionStatus: ExtractionStatus | null;
  skills: SkillResponse[];
  experiences: ExperienceResponse[];
  educations: EducationResponse[];
  hasVector: boolean;
}

export interface ProfileConfirmResponse {
  profileId: number;
  profileStatus: ProfileStatus;
  hasVector: boolean;
}

// --- Public Jobs, Recommendations, Feedback & Applications ---

export interface PublicJobListItem {
  jobId: number;
  title: string;
  companyName: string;
  companyLogoUrl: string | null;
  location: string | null;
  workType: WorkType | null;
  salaryMin: number | null;
  salaryMax: number | null;
  deadline: string | null;
  industryId: number | null;
  industryName: string | null;
  skills: string[];
  approvedAt: string | null;
}

export interface TinKyNangResponse {
  categoryId: number;
  name: string;
  weight: number | null;
}

export interface PublicJobDetail {
  jobId: number;
  title: string;
  description: string;
  requiredSkills: string | null;
  minExperience: number | null;
  jobLevel: JobLevel | null;
  location: string | null;
  salaryMin: number | null;
  salaryMax: number | null;
  workType: WorkType | null;
  deadline: string | null;
  industryId: number | null;
  industryName: string | null;
  company: {
    companyId: number;
    name: string;
    website: string | null;
    address: string | null;
    description: string | null;
    logoUrl: string | null;
    companySize: string | null;
  };
  skills: TinKyNangResponse[];
  approvedAt: string | null;
  createdAt: string;
  match: {
    score: number;
    matchedSkills: string[];
    missingSkills: string[];
  } | null;
  similarJobs: PublicJobListItem[];
}

export interface RecommendationItem {
  jobId: number;
  title: string;
  company: string;
  score: number;
  matchedSkills: string[];
  missingSkills: string[];
  deadline: string | null;
  behaviorDelta?: number | null;
  behaviorReason?: string | null;
}

export interface RecommendationBehaviorInsight {
  windowDays: number;
  savedCount: number;
  appliedCount: number;
  skippedCount: number;
  viewedCount: number;
  adjustedItemsCount: number;
}

export interface RecommendationFallbackJob {
  jobId: number;
  title: string;
  company: string;
  location: string | null;
  salaryMin: number | null;
  salaryMax: number | null;
  deadline: string | null;
}

export interface RecommendationResponse {
  generatedAt: string | null;
  fallback: 'PROFILE_NOT_CONFIRMED' | 'NO_MATCH' | null;
  items: RecommendationItem[];
  fallbackItems: {
    latestJobs: RecommendationFallbackJob[] | null;
    mostViewedJobs: RecommendationFallbackJob[] | null;
  } | null;
  suggestedSkills: string[];
  behaviorInsight?: RecommendationBehaviorInsight | null;
}

export interface RecommendationRefreshResponse {
  profileId: number;
  status: string;
  requestedAt: string;
}

export interface RecommendationStatusResponse {
  profileStatus: ProfileStatus | null;
  hasVector: boolean;
  status: string;
  lastGeneratedAt: string | null;
  expiresAt: string | null;
  cachedCount: number;
}

export interface SavedJobItem {
  jobId: number;
  title: string;
  companyName: string;
  companyLogoUrl: string | null;
  location: string | null;
  workType: WorkType | null;
  salaryMin: number | null;
  salaryMax: number | null;
  deadline: string | null;
  industryId: number | null;
  industryName: string | null;
  savedAt: string;
  open: boolean;
}

export interface PhanHoiResponse {
  feedbackId: number;
  jobId: number;
  action: FeedbackAction;
  recordedAt: string;
}

export interface CandidateApplicationItem {
  applicationId: number;
  jobId: number;
  jobTitle: string;
  company: string;
  location: string | null;
  status: ApplicationStatus;
  appliedAt: string;
  matchScore: number | null;
  canWithdraw: boolean;
}

export interface ApplyJobResponse {
  applicationId: number;
  jobId: number;
  cvId: number;
  coverLetter: string | null;
  status: ApplicationStatus;
  appliedAt: string;
  matchScore: number | null;
  matchedSkills: string[];
  missingSkills: string[];
}

export interface WithdrawApplicationResponse {
  applicationId: number;
  status: ApplicationStatus;
  updatedAt: string;
}

// --- Notifications ---

export interface NotificationItem {
  notifId: number;
  applicationId: number | null;
  jobId: number | null;
  title: string;
  content: string;
  createdAt: string;
  readAt: string | null;
  unread: boolean;
}

export interface NotificationPageResponse extends PageResponse<NotificationItem> {
  unreadCount: number;
}

export interface NotificationReadResponse {
  notifId: number;
  readAt: string;
}

// --- Employer ---

export interface CompanyProfile {
  companyId?: number;
  accountId?: number;
  name: string;
  website?: string | null;
  address?: string | null;
  description?: string | null;
  logoUrl?: string | null;
  industryId?: number | null;
  companySize?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface EmployerJobSkillRequest {
  categoryId: number;
  weight: number;
}

export interface EmployerJobRequest {
  title: string;
  description: string;
  requiredSkills?: string | null;
  minExperience?: number | null;
  jobLevel?: JobLevel | null;
  location?: string | null;
  salaryMin?: number | null;
  salaryMax?: number | null;
  workType?: WorkType | null;
  deadline?: string | null;
  industryId?: number | null;
  skills?: EmployerJobSkillRequest[];
}

export interface EmployerJobResponse {
  jobId: number;
  companyId: number;
  title: string;
  description: string | null;
  requiredSkills: string | null;
  minExperience: number | null;
  jobLevel: JobLevel | null;
  location: string | null;
  salaryMin: number | null;
  salaryMax: number | null;
  workType: WorkType | null;
  deadline: string | null;
  status: JobStatus;
  rejectReason: string | null;
  industryId: number | null;
  skills: TinKyNangResponse[];
  createdAt: string;
  updatedAt: string;
}

export interface EmployerJobListItem {
  jobId: number;
  title: string;
  status: JobStatus;
  location: string | null;
  workType: WorkType | null;
  salaryMin: number | null;
  salaryMax: number | null;
  deadline: string | null;
  applicationCount: number;
  rejectReason: string | null;
  submittedAt: string | null;
  approvedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface EmployerApplicationListItem {
  applicationId: number;
  profileId: number;
  fullName: string;
  desiredPosition: string | null;
  status: ApplicationStatus;
  appliedAt: string;
  matchScore: number | null;
}

export interface EmployerCvInfo {
  cvId: number;
  fileName: string;
  fileType: string;
  fileSizeKb: number | null;
  uploadedAt: string;
  extractionStatus: string;
  fileAvailable: boolean;
}

export interface EmployerApplicationDetail {
  applicationId: number;
  jobId: number;
  status: ApplicationStatus;
  appliedAt: string;
  matchScore: number | null;
  matchedSkills: string[];
  missingSkills: string[];
  coverLetter: string | null;
  note: string | null;
  candidate: {
    profileId: number;
    fullName: string;
    email: string;
    phone: string | null;
    location: string | null;
    desiredPosition: string | null;
    desiredSalaryMin: number | null;
    desiredSalaryMax: number | null;
    workType: string | null;
  };
  cv: EmployerCvInfo | null;
  skills: SkillResponse[];
  experiences: ExperienceResponse[];
  educations: EducationResponse[];
}

export interface UpdateApplicationStatusResponse {
  applicationId: number;
  status: ApplicationStatus;
  note: string | null;
  updatedAt: string;
}

export interface RecommendedCandidateItem {
  profileId: number;
  fullName: string;
  desiredPosition: string | null;
  location: string | null;
  matchScore: number;
  matchedSkills: string[];
  missingSkills: string[];
}

export interface RecommendedCandidateResponse {
  items: RecommendedCandidateItem[];
}

export interface RecommendedCandidateDetail {
  jobId: number | null;
  profileId: number;
  fullName: string;
  email: string;
  phone: string | null;
  location: string | null;
  desiredPosition: string | null;
  desiredSalaryMin: number | null;
  desiredSalaryMax: number | null;
  workType: WorkType | null;
  cv: EmployerCvInfo | null;
  skills: SkillResponse[];
  experiences: ExperienceResponse[];
  educations: EducationResponse[];
}

// --- Categories & Admin ---

export interface CategoryItem {
  categoryId: number;
  type: CategoryType;
  name: string;
  parentId: number | null;
  isActive: boolean;
  aliases: string[];
  createdAt: string;
  updatedAt: string;
}

export interface AdminCategoryRequest {
  name?: string | null;
  type?: CategoryType | null;
  isActive?: boolean | null;
  parentId?: number | null;
  aliases?: string[] | null;
}

export interface AdminUserItem {
  accountId: number;
  email: string;
  role: Role;
  status: AccountStatus;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface AdminAiTelemetry {
  totalFeedbackEvents: number;
  viewFeedbackCount: number;
  saveFeedbackCount: number;
  applyFeedbackCount: number;
  skipFeedbackCount: number;
  extractedSkillsCount: number;
  manualSkillsCount: number;
  extractedSkillRatio: number;
  profileVectorsCount: number;
  jobVectorsCount: number;
  modelVersion: string;
}

export interface AdminStatsResponse {
  totalJobs: number;
  draftJobs: number;
  pendingJobs: number;
  approvedJobs: number;
  rejectedJobs: number;
  closedJobs: number;
  totalCandidates: number;
  activeCandidates: number;
  unverifiedCandidates: number;
  lockedCandidates: number;
  totalApplications: number;
  submittedApplications: number;
  viewedApplications: number;
  interviewApplications: number;
  hiredApplications: number;
  rejectedApplications: number;
  withdrawnApplications: number;
  totalCvs: number;
  aiTelemetry?: AdminAiTelemetry | null;
}

export interface AdminPendingJobItem {
  jobId: number;
  title: string;
  companyId: number;
  companyName: string;
  industryId: number | null;
  industryName: string | null;
  location: string | null;
  jobLevel: JobLevel | null;
  workType: WorkType | null;
  deadline: string | null;
  submittedAt: string;
}

export interface AdminJobDetail {
  jobId: number;
  title: string;
  description: string | null;
  requiredSkills: string | null;
  minExperience: number | null;
  jobLevel: JobLevel | null;
  location: string | null;
  salaryMin: number | null;
  salaryMax: number | null;
  workType: WorkType | null;
  deadline: string | null;
  status: JobStatus;
  rejectReason: string | null;
  industryId: number | null;
  industryName: string | null;
  company: {
    companyId: number;
    name: string;
    website: string | null;
    address: string | null;
    logoUrl: string | null;
    companySize: string | null;
  };
  skills: TinKyNangResponse[];
  submittedAt: string | null;
  approvedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface AdminJobDecisionResponse {
  jobId: number;
  status: JobStatus;
  deadline: string | null;
  approvedAt: string | null;
  rejectReason: string | null;
  updatedAt: string;
  analysis: {
    jobId: number;
    status: string;
  } | null;
}


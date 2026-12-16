/** Shapes returned by the backend API. Money is always integer paise (GST-inclusive). */

export type Role = "SUPER_ADMIN" | "LOCATION_ADMIN" | "TRAINER";

export type Permission =
  | "DASHBOARD_VIEW"
  | "LOCATION_MANAGE"
  | "STAFF_VIEW"
  | "STAFF_MANAGE"
  | "PLAN_VIEW"
  | "PLAN_MANAGE"
  | "MEMBER_VIEW"
  | "MEMBER_VIEW_ASSIGNED"
  | "MEMBER_CREATE"
  | "MEMBER_UPDATE"
  | "MEMBER_TRANSFER"
  | "MEMBER_DELETE"
  | "MEMBER_EXPORT"
  | "LEAD_MANAGE"
  | "MEMBERSHIP_SELL"
  | "MEMBERSHIP_EXTEND"
  | "DISCOUNT_APPLY"
  | "PAYMENT_VIEW"
  | "PAYMENT_VOID"
  | "CASH_CLOSE"
  | "REPORT_VIEW"
  | "WEBSITE_MANAGE"
  | "NOTICE_MANAGE"
  | "IMPORT_RUN"
  | "AUDIT_VIEW";

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Staff {
  id: string;
  username: string;
  /** Missing for people who only appear on the website. */
  phone?: string;
  email?: string;
  fullName?: string;
  photoUrl?: string;
  bio?: string;
  /** True when the photo was uploaded to image storage (not just a pasted link). */
  photoUploaded: boolean;
  showOnWebsite: boolean;
  websiteTitle?: string;
  websiteOrder: number;
  /** The gym's owner (one person), shown as such on the website. Not the same as being a Super admin. */
  owner: boolean;
  loginEnabled: boolean;
  active: boolean;
  lastLoginAt?: string;
  roles: Role[];
  locationIds: string[];
  permissionOverrides: Partial<Record<Permission, boolean>>;
  effectivePermissions: Permission[];
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: "Bearer";
  expiresInSeconds: number;
  staff: Staff;
}

export interface Location {
  id: string;
  name: string;
  code: string;
  addressLine: string;
  country: string;
  city?: string;
  state?: string;
  pincode?: string;
  phone?: string;
  whatsappNumber?: string;
  email?: string;
  mapLink?: string;
  mapEmbedUrl?: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface PriceView {
  amountPaise: number;
  effectiveFrom: string;
}

export interface PlanLocationPricing {
  locationId: string;
  locationCode: string;
  locationName: string;
  available: boolean;
  offered: boolean;
  current?: PriceView;
  upcoming?: PriceView;
}

export interface Plan {
  id: string;
  name: string;
  durationMonths: number;
  description?: string;
  displayOrder: number;
  active: boolean;
  locations: PlanLocationPricing[];
  updatedAt: string;
  version: number;
}

export interface OfferedPlan {
  planId: string;
  name: string;
  durationMonths: number;
  description?: string;
  amountPaise: number;
  effectiveFrom: string;
}

export interface LocationPricing {
  locationId: string;
  asOf: string;
  plans: OfferedPlan[];
  joiningFeePaise: number;
  dayPassFeePaise: number;
}

export interface PriceHistoryItem {
  amountPaise: number;
  effectiveFrom: string;
  recordedAt: string;
  recordedBy?: string;
}

export interface CopyPricingResult {
  plansCopied: number;
  plansSkipped: number;
  feesCopied: boolean;
}

// ------------------------------------------------------------------ people (leads, trials, members)

export type PersonStage = "LEAD" | "TRIAL" | "MEMBER" | "INACTIVE";
export type Gender = "MALE" | "FEMALE" | "OTHER";
export type LeadSource = "WALK_IN" | "REFERRAL" | "WEBSITE_WHATSAPP" | "INSTAGRAM" | "PARTNER" | "OTHER";
export type FollowUpStatus = "NEW" | "CONTACTED" | "WILL_JOIN" | "NOT_INTERESTED" | "JOINED";
export type TrialType = "FREE" | "DAY_PASS";
export type PaymentMode = "CASH" | "UPI" | "CARD" | "BANK_TRANSFER" | "OTHER";
export type MembershipStanding = "ACTIVE" | "EXPIRED" | "NONE";

export interface PersonSummary {
  id: string;
  fullName: string;
  phone: string;
  stage: PersonStage;
  locationId: string;
  source?: LeadSource;
  assignedTrainerId?: string;
  trainerName?: string;
  followUpStatus?: FollowUpStatus;
  followUpDate?: string;
  joinedOn?: string;
  createdAt: string;
  paidUntil?: string;
  planName?: string;
  standing?: MembershipStanding;
  /** Days until the paid period ends (negative once expired). */
  daysLeft?: number;
}

export interface TrialView {
  id: string;
  visitDate: string;
  type: TrialType;
  feePaise: number;
  paymentMode?: PaymentMode;
  notes?: string;
  locationId: string;
  recordedBy?: string;
  createdAt: string;
}

export interface TransferView {
  id: string;
  fromLocationId: string;
  fromLocationName: string;
  toLocationId: string;
  toLocationName: string;
  reason?: string;
  transferredAt: string;
  transferredBy?: string;
}

export interface NoteView {
  id: string;
  body: string;
  createdAt: string;
  createdBy?: string;
}

export interface PersonDetail {
  id: string;
  fullName: string;
  phone: string;
  email?: string;
  gender?: Gender;
  dateOfBirth?: string;
  address?: string;
  emergencyContactName?: string;
  emergencyContactPhone?: string;
  photoUrl?: string;
  locationId: string;
  stage: PersonStage;
  source?: LeadSource;
  partnerName?: string;
  assignedTrainerId?: string;
  trainerName?: string;
  whatsappConsent: boolean;
  notes?: string;
  joinedOn?: string;
  followUpStatus?: FollowUpStatus;
  followUpDate?: string;
  paidUntil?: string;
  planName?: string;
  standing?: MembershipStanding;
  daysLeft?: number;
  createdAt: string;
  updatedAt: string;
  version: number;
  trials: TrialView[];
  transfers: TransferView[];
  noteEntries: NoteView[];
}

export interface PhoneLookup {
  exists: boolean;
  person?: PersonSummary;
}

export interface TrainerOption {
  id: string;
  name: string;
}

// ------------------------------------------------------------------ memberships and payments

export type MembershipPhase = "UPCOMING" | "ACTIVE" | "EXPIRED" | "CANCELLED";

export interface MembershipView {
  id: string;
  planId: string;
  planName: string;
  durationMonths: number;
  startDate: string;
  endDate: string;
  phase: MembershipPhase;
  daysLeft: number;
  extendedDays: number;
  legacy: boolean;
  createdAt: string;
  cancelReason?: string;
  /** Money fields are absent for people who may not see payments. */
  listPricePaise?: number;
  discountPaise?: number;
  discountReason?: string;
  joiningFeePaise?: number;
  finalPaise?: number;
  paymentId?: string;
  receiptNo?: string;
}

export interface SaleQuote {
  planId: string;
  planName: string;
  durationMonths: number;
  startDate: string;
  endDate: string;
  listPricePaise: number;
  joiningFeePaise: number;
  firstMembership: boolean;
  maxDiscountPaise: number;
  hasCurrentMembership: boolean;
  currentEndDate?: string;
}

export interface SaleResult {
  membership: MembershipView;
  paymentId: string;
  receiptNo: string;
  totalPaise: number;
}

export type PaymentType = "MEMBERSHIP" | "TRIAL" | "OTHER";
export type PaymentStatus = "PAID" | "VOIDED" | "REVERSAL";

export interface PaymentRow {
  id: string;
  receiptNo?: string;
  paidAt: string;
  personId: string;
  personName: string;
  personPhone: string;
  locationId: string;
  locationCode: string;
  type: PaymentType;
  amountPaise: number;
  mode: PaymentMode;
  reference?: string;
  collectedById?: string;
  collectedByName?: string;
  status: PaymentStatus;
  planName?: string;
  legacy: boolean;
  amountKnown: boolean;
  voidReason?: string;
}

export interface PaymentTotals {
  netPaise: number;
  count: number;
  byMode: Partial<Record<PaymentMode, number>>;
}

export interface PaymentList extends Page<PaymentRow> {
  totals: PaymentTotals;
}

export interface ReceiptDetail {
  payment: PaymentRow;
  gymName: string;
  locationName: string;
  locationAddress: string;
  locationPhone?: string;
  membershipId?: string;
  planName?: string;
  startDate?: string;
  endDate?: string;
  listPricePaise?: number;
  discountPaise?: number;
  discountReason?: string;
  joiningFeePaise?: number;
  notes?: string;
  voidedAt?: string;
  voidedByName?: string;
  voidReason?: string;
  reversedReceiptNo?: string;
  reversalReceiptNo?: string;
}

// ------------------------------------------------------------------ dashboard

export interface DashboardPeople {
  activeMembers: number;
  expiringSoon: number;
  expiredRecently: number;
  expiredTotal: number;
  membersWithoutPlan: number;
  newMembersThisMonth: number;
  leads: number;
  trials: number;
  followUpsDue: number;
}

export interface DashboardLocation {
  locationId: string;
  code: string;
  name: string;
  people: DashboardPeople;
  todayPaise?: number;
}

export interface DashboardSummary {
  asOf: string;
  expiringDays: number;
  recentlyExpiredDays: number;
  people: DashboardPeople;
  collections?: { todayPaise: number; todayCount: number; monthPaise: number; todayByMode: Partial<Record<PaymentMode, number>> };
  locations: DashboardLocation[];
}

// ------------------------------------------------------------------ bulk import

export interface ImportRowInput {
  name: string;
  phone: string;
  plan: string;
  startDate: string;
  collectedBy: string;
  paymentMode: string;
  amount: string;
}

export interface ImportRowResult {
  row: number;
  status: "OK" | "ERROR";
  errors: string[];
  fullName?: string;
  phone?: string;
  planId?: string;
  planName?: string;
  startDate?: string;
  endDate?: string;
  amountPaise?: number;
  amountGiven: boolean;
  mode?: PaymentMode;
  collectedById?: string;
  collectedByName?: string;
}

export interface ImportDryRun {
  rows: ImportRowResult[];
  okCount: number;
  errorCount: number;
}

export interface ImportCommit {
  batchId: string;
  imported: number;
  skipped: number;
  rows: ImportRowResult[];
}

export interface ImportBatch {
  id: string;
  locationId: string;
  locationCode: string;
  rowsTotal: number;
  rowsImported: number;
  rowsSkipped: number;
  status: "COMMITTED" | "ROLLED_BACK";
  createdAt: string;
  createdBy?: string;
  rolledBackAt?: string;
}

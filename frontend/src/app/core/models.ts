export interface SystemStatus {
  aiMode: string;
  githubMode: string;
  emailMode: string;
}

export interface WorkspaceCard {
  id: string;
  name: string;
  slug: string;
  role: string;
  demo: boolean;
}

export interface Session {
  token: string;
  user: { id: string; email: string; fullName: string };
  workspaces: WorkspaceCard[];
  system: SystemStatus;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}

export interface FeedbackItem {
  id: string;
  title: string;
  status: string;
  priority: string;
  category: string;
  productArea: string;
  source: string;
  customerName: string;
  customerEmail: string;
  assignee: string;
  createdAt: string;
}

export interface Analysis {
  provider: string;
  model: string;
  category: string;
  summary: string;
  problem: string;
  productArea: string;
  urgency: string;
  sentiment: string;
  labels: string[];
  supportingText: string;
  confidence: number;
  userCorrected: boolean;
}

export interface SimilarItem {
  feedbackId: string;
  title: string;
  score: number;
  basis: string;
}

export interface Activity {
  id: string;
  action: string;
  actor: string;
  createdAt: string;
  note: string;
  metadata: Record<string, unknown>;
}

export interface FeedbackDetail extends FeedbackItem {
  body: string;
  categoryLocked: boolean;
  submitterType: string;
  customerId: string;
  organization: string;
  assignedTo: string | null;
  updatedAt: string;
  analysis: Analysis | null;
  similar: SimilarItem[];
  activity: Activity[];
  tickets: { id: string; subject: string; status: string; priority: string }[];
}

export interface CustomerCard {
  id: string;
  name: string;
  email: string;
  organization: string;
  feedbackCount: number;
  openTickets: number;
}

export interface CustomerDetail extends CustomerCard {
  feedback: { id: string; title: string; category: string; status: string; createdAt: string }[];
  tickets: { id: string; subject: string; status: string; priority: string }[];
  opportunities: { id: string; title: string; status: string }[];
}

export interface Insights {
  totalFeedback: number;
  newThisWeek: number;
  openTickets: number;
  featureRequests: number;
  distinctCustomers: number;
  highPriorityOpen: number;
  byCategory: { key: string; count: number }[];
  byStatus: { key: string; count: number }[];
  topComplaints: Ranked[];
  topFeatures: Ranked[];
  themes: ThemeCard[];
  trend: { weekStart: string; count: number }[];
  highPriority: { id: string; title: string; priority: string; category: string; customerName: string }[];
}

export interface Ranked {
  label: string;
  count: number;
  distinctCustomers: number;
  sampleFeedbackId: string | null;
}

export interface ThemeCard {
  id: string;
  title: string;
  summary: string;
  status: string;
  feedbackCount: number;
  distinctCustomers: number;
  feedbackIds?: string[];
}

export interface ScoreFactor {
  key: string;
  label: string;
  rawDisplay: string;
  normalized: number | null;
  configuredWeight: number;
  effectiveWeight: number | null;
  contribution: number | null;
  available: boolean;
  note: string;
}

export interface OpportunityCard {
  id: string;
  title: string;
  problemStatement: string;
  status: string;
  priorityScore: number | null;
  distinctCustomers: number;
  feedbackCount: number;
  urgency: number | null;
  effort: number | null;
}

export interface OpportunityDetail extends OpportunityCard {
  description: string;
  strategicAlignment: number | null;
  businessImpact: number | null;
  scoreExplanation: { score?: number; factors?: ScoreFactor[]; missing?: string[] } | null;
  ownerId: string | null;
  feedback: { id: string; title: string; category: string; customerId: string; createdAt: string }[];
}

export interface RoadmapCard {
  id: string;
  opportunityId: string;
  title: string;
  problemStatement: string;
  status: string;
  position: number;
  priorityScore: number | null;
  ownerId: string | null;
  distinctCustomers: number;
  feedbackCount: number;
}

export interface EvidenceItem {
  feedbackId: string;
  customerName: string;
  quote: string;
  verified?: boolean;
  origin?: string;
}

export interface PrdContent {
  executiveSummary?: string;
  customerProblem?: string;
  evidence?: EvidenceItem[];
  targetUsers?: string;
  proposedSolution?: string;
  solutionOrigin?: string;
  goals?: string[];
  nonGoals?: string[];
  functionalRequirements?: { id?: string; text?: string; origin?: string; evidenceFeedbackIds?: string[] }[];
  nonFunctionalRequirements?: string[];
  userStories?: { story?: string; acceptanceCriteria?: string[]; origin?: string }[];
  dependencies?: string[];
  risks?: string[];
  openQuestions?: string[];
  successMetrics?: string[];
  missingInformation?: string[];
}

export interface Prd {
  id: string;
  opportunityId: string;
  title: string;
  status: string;
  currentVersion: number;
  content: PrdContent;
  versions: { id: string; versionNumber: number; changeSummary: string; createdAt: string }[];
}

export interface GeneratedTicket {
  prdVersion: number | null;
  id: string;
  prdId: string;
  title: string;
  description: string;
  requirements: string;
  acceptanceCriteria: string;
  dependencies: string;
  testCases: string;
  status: string;
  githubIssueNumber: number | null;
  githubIssueUrl: string | null;
  demoIssue: boolean;
  issueTracker: 'GITHUB' | 'JIRA' | null;
  externalIssueKey: string | null;
  externalIssueUrl: string | null;
}

export interface TicketCard {
  id: string;
  subject: string;
  status: string;
  priority: string;
  customerName: string;
  feedbackId: string;
  createdAt: string;
}

export interface TicketDetail {
  id: string;
  subject: string;
  status: string;
  priority: string;
  feedbackId: string;
  customerId: string;
  customerName: string;
  customerEmail: string;
  assignedTo: string | null;
  assignee: string;
  resolutionNotes: string;
  createdAt: string;
  updatedAt: string;
  messages: { id: string; direction: string; senderName: string; senderEmail: string; subject: string; body: string; receivedAt: string }[];
  notes: { id: string; body: string; author: string; createdAt: string }[];
}

export interface ChatAnswer {
  question: string;
  answer: string;
  liveModel: boolean;
  citations: { feedbackId: string; title: string; customerName: string; excerpt: string }[];
  uncertainty: string[];
  demo: boolean;
}

export interface ProjectView {
  id: string;
  name: string;
  publicId: string;
  allowedDomains: string;
  accentColor: string;
  githubDemo: boolean;
}

export interface Member {
  userId: string;
  fullName: string;
  email: string;
  role: string;
}

export interface Weights {
  customers: number;
  frequency: number;
  urgency: number;
  alignment: number;
  impact: number;
  effort: number;
}

export interface McpToken {
  id: string;
  name: string;
  preview: string;
  scope: 'READ' | 'DRAFT';
  createdAt: string;
  lastUsedAt: string | null;
  revokedAt: string | null;
  active: boolean;
}

export interface CreatedMcpToken {
  token: McpToken;
  secret: string;
}

export interface JiraStatus {
  mode: 'LIVE' | 'DEMO';
  enabled: boolean;
  baseUrl: string;
  email: string;
  projectKey: string;
  issueType: string;
  hasApiToken: boolean;
  message: string;
}

export interface JiraSettings {
  enabled: boolean;
  baseUrl?: string;
  email?: string;
  apiToken?: string;
  projectKey?: string;
  issueType?: string;
}

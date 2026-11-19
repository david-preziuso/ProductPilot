package com.productpilot.demo;

import com.productpilot.auth.AuthService;
import com.productpilot.clustering.ClusteringService;
import com.productpilot.domain.Domain.FeedbackSource;
import com.productpilot.domain.Domain.FeedbackStatus;
import com.productpilot.domain.Domain.PrdStatus;
import com.productpilot.domain.Domain.PriorityLevel;
import com.productpilot.domain.Domain.RoadmapStatus;
import com.productpilot.domain.Domain.SubmitterType;
import com.productpilot.domain.Domain.TicketStatus;
import com.productpilot.feedback.FeedbackService;
import com.productpilot.opportunity.OpportunityService;
import com.productpilot.persistence.Entities.Feedback;
import com.productpilot.persistence.FeedbackRepository;
import com.productpilot.persistence.UserRepository;
import com.productpilot.prd.PrdService;
import com.productpilot.security.UserPrincipal;
import com.productpilot.support.TicketService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.demo-seed", havingValue = "true")
public class DemoSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoSeeder.class);
    private final AuthService auth;
    private final UserRepository users;
    private final FeedbackService feedbackService;
    private final FeedbackRepository feedbackRepository;
    private final TicketService tickets;
    private final ClusteringService clustering;
    private final OpportunityService opportunities;
    private final PrdService prds;

    public DemoSeeder(AuthService auth, UserRepository users, FeedbackService feedbackService, FeedbackRepository feedbackRepository,
                      TicketService tickets, ClusteringService clustering, OpportunityService opportunities, PrdService prds) {
        this.auth = auth;
        this.users = users;
        this.feedbackService = feedbackService;
        this.feedbackRepository = feedbackRepository;
        this.tickets = tickets;
        this.clustering = clustering;
        this.opportunities = opportunities;
        this.prds = prds;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByEmailIgnoreCase("demo@productpilot.dev")) {
            return;
        }
        AuthService.Session session = auth.register("demo@productpilot.dev", "Demo1234!", "Avery Quinn", true);
        UserPrincipal principal = new UserPrincipal(session.user().id(), session.user().email(), session.user().fullName());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        UUID workspaceId = session.workspaces().get(0).id();
        try {
            Map<String, List<UUID>> groups = new LinkedHashMap<>();
            List<Seed> seeds = seeds();
            for (Seed seed : seeds) {
                Feedback item = feedbackService.create(new FeedbackService.NewFeedback(workspaceId, null, seed.name, seed.email, seed.org,
                        seed.title, seed.body, seed.area, FeedbackSource.WIDGET, seed.type, false, principal.id(),
                        Instant.now().minus(seed.daysAgo, ChronoUnit.DAYS)));
                item.status = seed.status;
                if (seed.priority != null) {
                    item.priority = seed.priority;
                }
                if (seed.daysAgo < 3) {
                    item.assignedTo = principal.id();
                }
                feedbackRepository.save(item);
                groups.computeIfAbsent(seed.group, key -> new ArrayList<>()).add(item.id);
                if (seed.ticket != null) {
                    var ticket = tickets.open(workspaceId, item.id, item.customerId, seed.title, seed.body, item.priority, seed.email, seed.name, principal.id());
                    if (seed.ticket != TicketStatus.OPEN) {
                        tickets.update(workspaceId, ticket.id, new TicketService.TicketUpdate(seed.ticket, null, principal.id(), seed.resolution));
                    }
                }
            }
            feedbackService.addNote(workspaceId, groups.get("sso").get(0), "Reproduced with a test IdP. The certificate rotation is the likely trigger. Waiting on their metadata file.");
            for (var entry : groups.entrySet()) {
                if (entry.getValue().size() >= 2 && !"misc".equals(entry.getKey())) {
                    clustering.createManual(workspaceId, titleFor(entry.getKey()), entry.getValue());
                }
            }
            clustering.refresh(workspaceId);
            UUID export = opportunity(workspaceId, "Bulk report export",
                    "Customers have to download reports one at a time.",
                    "The quotes describe the same job: package several reports into one download.",
                    4, 5, null, 3, RoadmapStatus.PLANNED, groups.get("export"));
            UUID performance = opportunity(workspaceId, "Dashboard load time",
                    "The main dashboard is slow enough that teams wait on it during standups.",
                    "Several customers describe multi-second or timing-out loads. No root cause is in the feedback.",
                    5, 4, null, 4, RoadmapStatus.IN_DEVELOPMENT, groups.get("performance"));
            opportunity(workspaceId, "SSO reliability",
                    "Admins cannot depend on SSO after identity-provider changes.",
                    "Sign-in failures are support tickets and product evidence at the same time.",
                    5, 5, null, 3, RoadmapStatus.RESEARCH, groups.get("sso"));
            opportunity(workspaceId, "CSV import failures",
                    "Large or non-ASCII CSV files fail without a useful explanation.",
                    "Customers are blocked on onboarding data, not asking for a new import destination.",
                    3, 3, null, 2, RoadmapStatus.UNDER_CONSIDERATION, groups.get("import"));
            opportunity(workspaceId, "Invoice PDF download",
                    "Billing contacts cannot download an invoice as a PDF.",
                    "The request is a download of an invoice they can already see.",
                    3, 2, null, 1, RoadmapStatus.PLANNED, groups.get("invoice"));
            opportunity(workspaceId, "Mobile navigation",
                    "People cannot find reports, billing, or settings on a phone.",
                    "This is a findability problem, separate from new mobile features.",
                    3, 3, null, 2, RoadmapStatus.UNDER_CONSIDERATION, groups.get("mobile"));
            opportunity(workspaceId, "Monday usage summary",
                    "Executives wanted a weekly usage email.",
                    "The customers who asked say the email is now in use.",
                    2, 3, null, 2, RoadmapStatus.SHIPPED, groups.get("usage"));
            opportunity(workspaceId, "Public write API",
                    "One customer asked for an API that creates dashboards.",
                    "There is a single request and no recorded strategic reason to build it now.",
                    2, null, null, 5, RoadmapStatus.DECLINED, groups.get("api"));
            var draft = prds.generate(workspaceId, export, false);
            var approved = prds.generate(workspaceId, performance, false);
            prds.save(workspaceId, approved.id(), approved.content(), "Approved for the performance work already in development", PrdStatus.APPROVED);
            var drafted = prds.generateTickets(workspaceId, approved.id());
            if (!drafted.isEmpty()) {
                prds.publish(workspaceId, drafted.get(0).id(), true);
            }
            log.info("Seeded Northstar Analytics demo workspace {} with PRD {}", workspaceId, draft.id());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private UUID opportunity(UUID workspaceId, String title, String problem, String description, Integer urgency,
                             Integer alignment, Integer impact, Integer effort, RoadmapStatus status, List<UUID> feedbackIds) {
        return opportunities.create(workspaceId, new OpportunityService.WriteRequest(title, problem, description, urgency,
                alignment, impact, effort, null, status, feedbackIds)).id();
    }

    private static String titleFor(String group) {
        return switch (group) {
            case "export" -> "Bulk report export";
            case "performance" -> "Slow dashboard";
            case "sso" -> "SSO sign-in failures";
            case "import" -> "CSV import failures";
            case "invoice" -> "Invoice PDFs";
            case "notifications" -> "Noisy notifications";
            case "mobile" -> "Mobile navigation";
            case "usage" -> "Monday usage email";
            default -> "Related feedback";
        };
    }

    private static List<Seed> seeds() {
        List<Seed> rows = new ArrayList<>();
        rows.add(seed("Maya Chen", "maya@lumenhq.com", "Lumen HQ", "Export several reports at once", "I wish I could export multiple reports at once. Downloading them one by one before the Monday meeting is slowing our ops team down.", "Reports", 6, "export", FeedbackStatus.TRIAGED, null, null, null));
        rows.add(seed("Owen Brooks", "owen@northwind.io", "Northwind", "Downloading reports takes too long", "Downloading every report individually takes too long. Our analyst blocks an hour every Friday just to collect them.", "Reports", 9, "export", FeedbackStatus.TRIAGED, null, null, null));
        rows.add(seed("Priya Shah", "priya@harborpay.com", "Harbor Pay", "Bulk report downloads", "Please add bulk report downloads. We prepare the same eight reports for the board every month.", "Reports", 12, "export", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Luis Ortega", "luis@fieldnote.app", "Fieldnote", "Zip of monthly reports", "Our finance team needs a zip of all monthly reports. Saving them one by one is how mistakes get into the board deck.", "Reports", 15, "export", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Hannah Kim", "hannah@brightpath.co", "Brightpath", "Export several dashboards", "Can we export several dashboards in one action? I currently repeat the same download twelve times.", "Reports", 4, "export", FeedbackStatus.IN_PROGRESS, null, null, null));
        rows.add(seed("Jonah Adler", "jonah@copperline.com", "Copperline", "Bulk export to CSV", "Bulk export to CSV would save us hours each Friday. Individual downloads are easy to miss.", "Reports", 18, "export", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Amira Hassan", "amira@sundial.health", "Sundial Health", "Twelve regional reports", "I have to download twelve regional reports separately. A single package would let the regional leads self-serve.", "Reports", 21, "export", FeedbackStatus.TRIAGED, null, null, null));
        rows.add(seed("Maya Chen", "maya@lumenhq.com", "Lumen HQ", "Still no multi-report export", "Following up: there is still no way to export multiple reports together. We are still doing it by hand.", "Reports", 2, "export", FeedbackStatus.WAITING_ON_CUSTOMER, null, null, null));
        rows.add(seed("Chris Dalton", "chris@paperlane.io", "Paperlane", "Dashboard takes ten seconds", "The main dashboard takes more than ten seconds to load every morning. Standup starts before the charts appear.", "Dashboard", 3, "performance", FeedbackStatus.IN_PROGRESS, TicketStatus.OPEN, PriorityLevel.HIGH, null));
        rows.add(seed("Elena Rossi", "elena@voltgrid.com", "Voltgrid", "Charts spin on Mondays", "Dashboard charts spin forever on Mondays. I refresh twice and then give up and use last week's screenshot.", "Dashboard", 8, "performance", FeedbackStatus.IN_PROGRESS, TicketStatus.RESOLVED, PriorityLevel.HIGH, "Shared a temporary workaround: open the dashboard once, then reload. The underlying slowness is still an open product issue."));
        rows.add(seed("Sam Patel", "sam@kindredops.com", "Kindred Ops", "Overview page is slow", "The overview page is painfully slow when we have a full quarter of data. It feels broken even though the numbers are right.", "Dashboard", 11, "performance", FeedbackStatus.TRIAGED, null, null, null));
        rows.add(seed("Nora Williams", "nora@atlasfreight.com", "Atlas Freight", "Load time during standup", "Dashboard load time makes the product feel broken during standups. People joke about it, which is not the relationship we want.", "Dashboard", 16, "performance", FeedbackStatus.TRIAGED, null, null, null));
        rows.add(seed("Ben Okonkwo", "ben@marlowe.dev", "Marlowe", "Home dashboard timeout", "Can you speed up the home dashboard? It often times out before the revenue chart renders.", "Dashboard", 20, "performance", FeedbackStatus.NEW, null, PriorityLevel.HIGH, null));
        rows.add(seed("Chris Dalton", "chris@paperlane.io", "Paperlane", "Executive dashboard still slow", "Still seeing 15 second loads on the executive dashboard this week. The rest of the app is fine.", "Dashboard", 1, "performance", FeedbackStatus.IN_PROGRESS, null, PriorityLevel.HIGH, null));
        rows.add(seed("Grace Liu", "grace@petalmail.com", "Petal", "SSO fails for admins", "SSO login fails for half our admins with an invalid_grant error. They cannot sign in at all this morning.", "Authentication", 1, "sso", FeedbackStatus.IN_PROGRESS, TicketStatus.OPEN, PriorityLevel.URGENT, null));
        rows.add(seed("Ivan Petrov", "ivan@clearledger.io", "Clearledger", "Okta SSO after certificate rotation", "Okta SSO is broken after we rotated certificates. The error is invalid_grant and it blocks the whole finance team.", "Authentication", 5, "sso", FeedbackStatus.IN_PROGRESS, TicketStatus.PENDING, PriorityLevel.URGENT, null));
        rows.add(seed("Sofia Martins", "sofia@ridgeandco.com", "Ridge & Co", "SSO login loop", "I can't sign in with SSO. It loops back to the login page and never opens the workspace.", "Authentication", 7, "sso", FeedbackStatus.TRIAGED, null, PriorityLevel.HIGH, null));
        rows.add(seed("Theo Nguyen", "theo@launchpad.studio", "Launchpad", "SAML blank page", "SAML login returns a blank page for our workspace. Password login still works, SSO does not.", "Authentication", 13, "sso", FeedbackStatus.NEW, null, PriorityLevel.HIGH, null));
        rows.add(seed("Grace Liu", "grace@petalmail.com", "Petal", "SSO still broken for finance", "SSO is still broken for our finance admins this morning. They are sharing one password login, which we do not want.", "Authentication", 0, "sso", FeedbackStatus.IN_PROGRESS, null, PriorityLevel.URGENT, null));
        rows.add(seed("Rachel Green", "rachel@homestead.app", "Homestead", "CSV import stops at 5000 rows", "CSV import fails when the file has more than 5,000 rows. The message only says something went wrong.", "Imports", 10, "import", FeedbackStatus.TRIAGED, TicketStatus.OPEN, PriorityLevel.HIGH, null));
        rows.add(seed("Daniel Cho", "daniel@orbitmail.co", "Orbit Mail", "Import stops at row 200", "Importing customers from CSV stops at row 200 with a generic error. I cannot tell which cell is the problem.", "Imports", 14, "import", FeedbackStatus.NEW, TicketStatus.WAITING_ON_CUSTOMER, null, null));
        rows.add(seed("Fatima Noor", "fatima@qanun.legal", "Qanun", "UTF-8 CSV rejected", "The CSV importer rejects our file because of a UTF-8 header. The same file opens in a spreadsheet.", "Imports", 19, "import", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Leo Berg", "leo@stackwell.io", "Stackwell", "CSV upload reports success", "Bulk CSV upload reports success but no rows appear. I tried twice with the same file.", "Imports", 25, "import", FeedbackStatus.TRIAGED, null, null, null));
        rows.add(seed("Maya Chen", "maya@lumenhq.com", "Lumen HQ", "Download invoices as PDF", "We need to download invoices as PDF for our accountant. Copying the amounts into a document is the current process.", "Billing", 9, "invoice", FeedbackStatus.TRIAGED, TicketStatus.OPEN, null, null));
        rows.add(seed("Owen Brooks", "owen@northwind.io", "Northwind", "Last month's invoice PDF", "The billing page will not give me a PDF of last month's invoice. Our AP tool rejects screenshots.", "Billing", 17, "invoice", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Priya Shah", "priya@harborpay.com", "Harbor Pay", "Invoice PDF for AP", "Please add invoice PDF downloads. Our AP team is blocked until they have a file they can attach.", "Billing", 22, "invoice", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Maya Chen", "maya@lumenhq.com", "Lumen HQ", "Still copying invoice amounts", "Any update on PDF invoices? We are still copying amounts by hand before the books close.", "Billing", 3, "invoice", FeedbackStatus.WAITING_ON_CUSTOMER, null, null, null));
        rows.add(seed("Luis Ortega", "luis@fieldnote.app", "Fieldnote", "Too many comment emails", "I get dozens of email notifications for comments I already saw in the product. I am close to filtering the domain.", "Notifications", 6, "notifications", FeedbackStatus.TRIAGED, TicketStatus.CLOSED, null, "Told Luis that per-thread mute exists. He still wants a digest, so the product request stays open."));
        rows.add(seed("Hannah Kim", "hannah@brightpath.co", "Brightpath", "Daily notification digest", "Notification emails are too noisy. I need a daily digest instead of a message for every comment.", "Notifications", 11, "notifications", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Jonah Adler", "jonah@copperline.com", "Copperline", "Turn off per-comment email", "Please let me turn off per-comment emails without leaving the workspace entirely.", "Notifications", 27, "notifications", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Luis Ortega", "luis@fieldnote.app", "Fieldnote", "Mute still sends mail", "Muting a thread still sends me mail. I muted three threads yesterday and received all of them overnight.", "Notifications", 2, "notifications", FeedbackStatus.TRIAGED, null, null, null));
        rows.add(seed("Amira Hassan", "amira@sundial.health", "Sundial Health", "Mobile nav hides reports", "The mobile nav hides the reports section. I can't find it on my phone before a site visit.", "Mobile", 8, "mobile", FeedbackStatus.NEW, TicketStatus.OPEN, null, null));
        rows.add(seed("Chris Dalton", "chris@paperlane.io", "Paperlane", "Phone menu covers the page", "Navigation on a phone is confusing. The menu covers the page and I cannot tell which item I tapped.", "Mobile", 18, "mobile", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Elena Rossi", "elena@voltgrid.com", "Voltgrid", "Settings hard to find on mobile", "I couldn't figure out how to open settings on mobile. The label is not on the first screen.", "Mobile", 24, "mobile", FeedbackStatus.TRIAGED, null, null, null));
        rows.add(seed("Amira Hassan", "amira@sundial.health", "Sundial Health", "Billing missing on mobile", "The mobile menu still does not show billing. I had to switch to a laptop to download anything.", "Mobile", 4, "mobile", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Sam Patel", "sam@kindredops.com", "Kindred Ops", "Dark mode at night", "Dark mode would help when I check metrics at night. The white charts are harsh in a dark room.", "Appearance", 5, "misc", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Nora Williams", "nora@atlasfreight.com", "Atlas Freight", "A darker theme", "A dark theme would be easier on the eyes during overnight operations reviews.", "Appearance", 29, "misc", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Ben Okonkwo", "ben@marlowe.dev", "Marlowe", "Invite without billing access", "How do I invite a teammate without giving them billing access? I do not want every engineer to see invoices.", "Authentication", 7, "misc", FeedbackStatus.RESOLVED, null, null, null));
        rows.add(seed("Grace Liu", "grace@petalmail.com", "Petal", "Reset a viewer password", "How do I reset a viewer's password if they are not an admin? The settings page only shows my own account.", "Authentication", 15, "misc", FeedbackStatus.RESOLVED, null, null, null));
        rows.add(seed("Ivan Petrov", "ivan@clearledger.io", "Clearledger", "Date filter is confusing", "The date filter on reports is confusing. I keep selecting the wrong quarter because the labels are only months.", "Reports", 23, "misc", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Sofia Martins", "sofia@ridgeandco.com", "Ridge & Co", "Saved filters", "Saved filters would help. I rebuild the same customer segment every day before the pipeline review.", "Reports", 26, "misc", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Theo Nguyen", "theo@launchpad.studio", "Launchpad", "Export to a spreadsheet", "Could we export a dashboard to a spreadsheet, not only CSV? Our partners do not open CSV files.", "Reports", 30, "misc", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Daniel Cho", "daniel@orbitmail.co", "Orbit Mail", "Crash on an empty date range", "The app crashed when I opened a report with an empty date range. The page went blank and I had to reload.", "Reports", 2, "misc", FeedbackStatus.IN_PROGRESS, TicketStatus.OPEN, PriorityLevel.URGENT, null));
        rows.add(seed("Fatima Noor", "fatima@qanun.legal", "Qanun", "500 when renaming a dashboard", "I get a 500 error when renaming a dashboard that already has a long name. The rename never saves.", "Dashboard", 6, "misc", FeedbackStatus.TRIAGED, TicketStatus.PENDING, PriorityLevel.HIGH, null));
        rows.add(seed("Leo Berg", "leo@stackwell.io", "Stackwell", "Weekly usage email is working", "The weekly usage email is exactly what our execs needed. They read it before the Monday meeting.", "Reports", 40, "usage", FeedbackStatus.RESOLVED, null, null, null));
        rows.add(seed("Sofia Martins", "sofia@ridgeandco.com", "Ridge & Co", "Monday usage summary", "Thanks for shipping the Monday usage summary. We use it in leadership and no longer export that chart by hand.", "Reports", 36, "usage", FeedbackStatus.RESOLVED, null, null, null));
        rows.add(seed("Hannah Kim", "hannah@brightpath.co", "Brightpath", "Search shortcut", "A keyboard shortcut for search would be great. I use search dozens of times a day.", "General", 28, "misc", FeedbackStatus.NEW, null, null, null));
        rows.add(seed("Jonah Adler", "jonah@copperline.com", "Copperline", "API that creates dashboards", "We need API access for creating dashboards, not only reading them. Our internal tool cannot push a new board today.", "API", 31, "api", FeedbackStatus.CLOSED, null, null, null));
        rows.add(seed("Priya Shah", "priya@harborpay.com", "Harbor Pay", "Onboarding checklist disappeared", "The onboarding checklist disappeared before I finished it. I cannot tell which setup steps are still open.", "Onboarding", 4, "misc", FeedbackStatus.NEW, null, PriorityLevel.MEDIUM, null));
        rows.add(seed("Owen Brooks", "owen@northwind.io", "Northwind", "What active workspace means", "Can you explain what active workspace means in the usage chart? The tooltip does not define it.", "Dashboard", 12, "misc", FeedbackStatus.RESOLVED, TicketStatus.RESOLVED, null, "Defined active workspace as a workspace with a signed-in member in the last 7 days. Owen was satisfied."));
        if (rows.size() != 50) {
            throw new IllegalStateException("Expected 50 demo feedback rows, found " + rows.size());
        }
        long ticketCount = rows.stream().filter(row -> row.ticket != null).count();
        if (ticketCount != 12) {
            throw new IllegalStateException("Expected 12 demo tickets, found " + ticketCount);
        }
        return rows;
    }

    private static Seed seed(String name, String email, String org, String title, String body, String area, int daysAgo,
                             String group, FeedbackStatus status, TicketStatus ticket, PriorityLevel priority, String resolution) {
        SubmitterType type = switch (group) {
            case "sso", "performance" -> SubmitterType.BUG;
            case "misc" -> body.toLowerCase().startsWith("how ") || body.toLowerCase().startsWith("can you explain") ? SubmitterType.SUPPORT_QUESTION : SubmitterType.GENERAL;
            default -> SubmitterType.FEATURE_REQUEST;
        };
        return new Seed(name, email, org, title, body, area, daysAgo, group, status, ticket, priority, resolution, type);
    }

    private record Seed(String name, String email, String org, String title, String body, String area, int daysAgo, String group,
                        FeedbackStatus status, TicketStatus ticket, PriorityLevel priority, String resolution, SubmitterType type) {}
}

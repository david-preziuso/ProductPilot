package com.productpilot.prd;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.view.RedirectView;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class PrdController {
    private final PrdService prds;
    private final GithubPublisher github;
    private final JiraPublisher jira;

    public PrdController(PrdService prds, GithubPublisher github, JiraPublisher jira) {
        this.prds = prds;
        this.github = github;
        this.jira = jira;
    }

    @PostMapping("/api/workspaces/{workspaceId}/opportunities/{opportunityId}/prd")
    public PrdService.PrdView generate(@PathVariable UUID workspaceId, @PathVariable UUID opportunityId,
                                      @RequestParam(defaultValue = "false") boolean regenerate) {
        return prds.generate(workspaceId, opportunityId, regenerate);
    }

    @GetMapping("/api/workspaces/{workspaceId}/prds/{prdId}")
    public PrdService.PrdView get(@PathVariable UUID workspaceId, @PathVariable UUID prdId) {
        return prds.get(workspaceId, prdId);
    }

    @PutMapping("/api/workspaces/{workspaceId}/prds/{prdId}")
    public PrdService.PrdView save(@PathVariable UUID workspaceId, @PathVariable UUID prdId, @RequestBody PrdService.SaveRequest request) {
        return prds.save(workspaceId, prdId, request.content(), request.changeSummary(), request.status());
    }

    @PostMapping("/api/workspaces/{workspaceId}/prds/{prdId}/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    public List<PrdService.TicketView> tickets(@PathVariable UUID workspaceId, @PathVariable UUID prdId) {
        return prds.generateTickets(workspaceId, prdId);
    }

    @GetMapping("/api/workspaces/{workspaceId}/prds/{prdId}/tickets")
    public List<PrdService.TicketView> listTickets(@PathVariable UUID workspaceId, @PathVariable UUID prdId) {
        return prds.tickets(workspaceId, prdId);
    }

    @PatchMapping("/api/workspaces/{workspaceId}/generated-tickets/{ticketId}")
    public PrdService.TicketView updateTicket(@PathVariable UUID workspaceId, @PathVariable UUID ticketId,
                                              @RequestBody PrdService.TicketWrite write) {
        return prds.updateTicket(workspaceId, ticketId, write);
    }

    @PostMapping("/api/workspaces/{workspaceId}/generated-tickets/{ticketId}/publish")
    public PrdService.TicketView publish(@PathVariable UUID workspaceId, @PathVariable UUID ticketId,
                                         @Valid @RequestBody PrdService.PublishRequest request) {
        return prds.publish(workspaceId, ticketId, request.confirm());
    }

    @GetMapping("/api/workspaces/{workspaceId}/integrations/github")
    public Map<String, Object> githubStatus(@PathVariable UUID workspaceId) {
        return github.status(workspaceId);
    }

    @PostMapping("/api/workspaces/{workspaceId}/integrations/github/connect")
    public Map<String, Object> connect(@PathVariable UUID workspaceId) {
        return github.connect(workspaceId);
    }

    @PutMapping("/api/workspaces/{workspaceId}/integrations/github")
    public Map<String, Object> repo(@PathVariable UUID workspaceId, @RequestBody Map<String, String> body) {
        return github.saveRepo(workspaceId, body.get("repo"));
    }

    @GetMapping("/api/workspaces/{workspaceId}/integrations/jira")
    public Map<String, Object> jiraStatus(@PathVariable UUID workspaceId) {
        return jira.status(workspaceId);
    }

    @PutMapping("/api/workspaces/{workspaceId}/integrations/jira")
    public Map<String, Object> saveJira(@PathVariable UUID workspaceId, @RequestBody JiraPublisher.SaveRequest body) {
        return jira.save(workspaceId, body);
    }

    @GetMapping("/api/integrations/github/callback")
    public RedirectView callback(@RequestParam(required = false) String code, @RequestParam(required = false) String state) {
        return new RedirectView(github.callback(code, state));
    }
}

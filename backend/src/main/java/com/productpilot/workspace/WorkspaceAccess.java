package com.productpilot.workspace;

import com.productpilot.common.ApiException;
import com.productpilot.domain.Domain.MemberRole;
import com.productpilot.persistence.Entities.WorkspaceMember;
import com.productpilot.persistence.WorkspaceMemberRepository;
import com.productpilot.security.CurrentUser;
import com.productpilot.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class WorkspaceAccess {
    private final WorkspaceMemberRepository members;

    public WorkspaceAccess(WorkspaceMemberRepository members) {
        this.members = members;
    }

    public UserPrincipal current() {
        return CurrentUser.get();
    }

    public WorkspaceMember requireMember(UUID workspaceId) {
        UserPrincipal principal = current();
        return members.findByWorkspaceIdAndUserId(workspaceId, principal.id())
                .orElseThrow(() -> ApiException.notFound("Workspace not found."));
    }

    public WorkspaceMember requireOwner(UUID workspaceId) {
        WorkspaceMember member = requireMember(workspaceId);
        if (member.role != MemberRole.OWNER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Only a workspace owner can do that.");
        }
        return member;
    }
}

package com.d4m0n1.clouddrive.sharing.service;

import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.common.AppProperties;
import com.d4m0n1.clouddrive.common.Ids;
import com.d4m0n1.clouddrive.common.RateLimitProperties;
import com.d4m0n1.clouddrive.common.SharingProperties;
import com.d4m0n1.clouddrive.common.mail.MailClient;
import com.d4m0n1.clouddrive.common.ratelimit.RateLimitService;
import com.d4m0n1.clouddrive.common.web.ApiException;
import com.d4m0n1.clouddrive.files.domain.NodeStatus;
import com.d4m0n1.clouddrive.files.domain.NodeType;
import com.d4m0n1.clouddrive.files.service.NodeRef;
import com.d4m0n1.clouddrive.files.service.NodeService;
import com.d4m0n1.clouddrive.sharing.domain.AccessGrant;
import com.d4m0n1.clouddrive.sharing.domain.PublicLink;
import com.d4m0n1.clouddrive.sharing.repository.AccessGrantRepository;
import com.d4m0n1.clouddrive.sharing.repository.PublicLinkRepository;
import com.d4m0n1.clouddrive.sharing.web.CreateGrantRequest;
import com.d4m0n1.clouddrive.sharing.web.GrantResponse;
import com.d4m0n1.clouddrive.sharing.web.LinkResponse;
import com.d4m0n1.clouddrive.sharing.web.SharingOverviewResponse;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SharingService {

    private static final Logger log = LoggerFactory.getLogger(SharingService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern NICKNAME = Pattern.compile("^[A-Za-z0-9._-]{3,30}$");
    private static final String NOT_FOUND = "This object no longer exists";

    private final PublicLinkRepository links;
    private final AccessGrantRepository grants;
    private final NodeService nodes;
    private final UserRepository users;
    private final MailClient mailClient;
    private final AppProperties app;
    private final SharingProperties sharingProperties;
    private final RateLimitService rateLimits;
    private final RateLimitProperties rateLimitProperties;

    public SharingService(
            PublicLinkRepository links,
            AccessGrantRepository grants,
            NodeService nodes,
            UserRepository users,
            MailClient mailClient,
            AppProperties app,
            SharingProperties sharingProperties,
            RateLimitService rateLimits,
            RateLimitProperties rateLimitProperties) {
        this.links = links;
        this.grants = grants;
        this.nodes = nodes;
        this.users = users;
        this.mailClient = mailClient;
        this.app = app;
        this.sharingProperties = sharingProperties;
        this.rateLimits = rateLimits;
        this.rateLimitProperties = rateLimitProperties;
    }

    @Transactional
    public LinkResponse createLink(UUID ownerId, UUID nodeId) {
        User owner = requireConfirmedOwner(ownerId);
        NodeRef node = requireOwnedActive(ownerId, nodeId);
        Optional<PublicLink> existing = links.findByNodeId(node.id());
        if (existing.isPresent()) {
            return linkResponse(existing.get());
        }

        if (rateLimitProperties.enabled()) {
            RateLimitProperties.Sharing limits = rateLimitProperties.sharing();
            rateLimits.consumeOrThrow(new RateLimitService.Limit(
                    "public-link:" + ownerId,
                    limits.linksPerDay(),
                    limits.window()));
        }

        PublicLink link = new PublicLink(Ids.uuidV7(), node.id(), newToken(), Instant.now());
        try {
            links.saveAndFlush(link);
        }
        catch (DataIntegrityViolationException ex) {
            return links.findByNodeId(node.id())
                    .map(this::linkResponse)
                    .orElseThrow(() -> ex);
        }
        return linkResponse(link);
    }

    @Transactional(readOnly = true)
    public LinkResponse getLink(UUID ownerId, UUID nodeId) {
        requireConfirmedOwner(ownerId);
        requireOwned(ownerId, nodeId);
        return links.findByNodeId(nodeId)
                .map(this::linkResponse)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Link not found"));
    }

    @Transactional
    public void deleteLink(UUID ownerId, UUID nodeId) {
        requireConfirmedOwner(ownerId);
        requireOwned(ownerId, nodeId);
        PublicLink link = links.findByNodeId(nodeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Link not found"));
        links.delete(link);
    }

    @Transactional
    public GrantResponse createGrant(UUID ownerId, UUID nodeId, CreateGrantRequest request) {
        User owner = requireConfirmedOwner(ownerId);
        NodeRef node = requireOwnedActive(ownerId, nodeId);
        String recipient = request.recipient();
        Instant now = Instant.now();

        if (recipient.indexOf('@') >= 0) {
            return grantByEmail(owner, node, recipient, now);
        }
        return grantByNickname(owner, node, recipient, now);
    }

    @Transactional(readOnly = true)
    public List<GrantResponse> listGrants(UUID ownerId, UUID nodeId) {
        requireConfirmedOwner(ownerId);
        requireOwned(ownerId, nodeId);
        return grants.findByNodeId(nodeId).stream()
                .map(this::grantResponse)
                .toList();
    }

    @Transactional
    public void deleteGrant(UUID ownerId, UUID nodeId, UUID grantId) {
        requireConfirmedOwner(ownerId);
        requireOwned(ownerId, nodeId);
        AccessGrant grant = grants.findById(grantId)
                .filter(found -> found.getNodeId().equals(nodeId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        grants.delete(grant);
    }

    @Transactional(readOnly = true)
    public SharingOverviewResponse overview(UUID ownerId) {
        requireConfirmedOwner(ownerId);
        List<SharingOverviewResponse.LinkItem> linkItems = new ArrayList<>();
        for (PublicLink link : links.findByOwnerId(ownerId)) {
            Optional<NodeRef> node = nodes.find(link.getNodeId());
            if (node.isEmpty()) {
                continue;
            }
            NodeRef found = node.get();
            linkItems.add(new SharingOverviewResponse.LinkItem(
                    found.id(),
                    found.name(),
                    found.type(),
                    link.getToken(),
                    url(link.getToken()),
                    link.getCreatedAt()));
        }

        List<SharingOverviewResponse.GrantItem> grantItems = new ArrayList<>();
        for (AccessGrant grant : grants.findByOwnerId(ownerId)) {
            Optional<NodeRef> node = nodes.find(grant.getNodeId());
            if (node.isEmpty()) {
                continue;
            }
            NodeRef found = node.get();
            String nickname = grant.getGranteeId() == null
                    ? null
                    : users.findById(grant.getGranteeId()).map(User::getNickname).orElse(null);
            grantItems.add(new SharingOverviewResponse.GrantItem(
                    grant.getId(),
                    found.id(),
                    found.name(),
                    found.type(),
                    nickname,
                    grant.getGranteeEmail(),
                    grant.getCreatedAt(),
                    grant.getExpiresAt()));
        }
        return new SharingOverviewResponse(linkItems, grantItems);
    }

    @Transactional
    public void claimEmail(String email, UUID userId) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        for (AccessGrant grant : grants.findByGranteeEmail(normalized)) {
            Optional<NodeRef> node = nodes.find(grant.getNodeId());
            if (node.isEmpty()
                    || node.get().ownerId().equals(userId)
                    || grants.existsByNodeIdAndGranteeId(grant.getNodeId(), userId)) {
                grants.delete(grant);
                continue;
            }
            grant.claim(userId);
        }
    }

    @Transactional
    public int purgeExpired(Instant now) {
        int deleted = grants.deleteByExpiresAtBefore(now);
        if (deleted > 0) {
            log.info("Deleted {} expired shared access grant(s)", deleted);
        }
        return deleted;
    }

    private GrantResponse grantByNickname(User owner, NodeRef node, String nickname, Instant now) {
        if (!NICKNAME.matcher(nickname).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid nickname");
        }
        User grantee = users.findByNicknameIgnoreCase(nickname)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        if (grantee.getId().equals(owner.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot share with yourself");
        }
        if (grants.findByNodeIdAndGranteeId(node.id(), grantee.getId()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Access already granted");
        }

        AccessGrant grant = grants.save(AccessGrant.forUser(Ids.uuidV7(), node.id(), grantee.getId(), now));
        sendGrantedMail(grantee.getEmail(), owner, node, false);
        return new GrantResponse(grant.getId(), grantee.getNickname());
    }

    private GrantResponse grantByEmail(User owner, NodeRef node, String rawEmail, Instant now) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(email).matches() || email.length() > 254) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid email");
        }
        if (email.equals(owner.getEmail())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot share with yourself");
        }
        if (grants.findByNodeIdAndGranteeEmail(node.id(), email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Access already granted");
        }

        Optional<User> existing = users.findByEmail(email);
        boolean confirmed = existing.isPresent() && existing.get().getEmailConfirmedAt() != null;
        if (confirmed && grants.findByNodeIdAndGranteeId(node.id(), existing.get().getId()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Access already granted");
        }

        if (rateLimitProperties.enabled()) {
            RateLimitProperties.Sharing limits = rateLimitProperties.sharing();
            rateLimits.consumeOrThrow(new RateLimitService.Limit(
                    "email-grant:" + owner.getId(),
                    limits.emailGrantsPerDay(),
                    limits.window()));
        }

        if (confirmed) {
            AccessGrant grant = grants.save(
                    AccessGrant.forUser(Ids.uuidV7(), node.id(), existing.get().getId(), now));
            sendGrantedMail(email, owner, node, false);
            return new GrantResponse(grant.getId(), email);
        }

        Instant expiresAt = now.plus(sharingProperties.emailGrantTtl());
        AccessGrant grant = grants.save(AccessGrant.forEmail(Ids.uuidV7(), node.id(), email, expiresAt, now));
        sendGrantedMail(email, owner, node, true);
        return new GrantResponse(grant.getId(), email);
    }

    private void sendGrantedMail(String email, User owner, NodeRef node, boolean invite) {
        String objectName = node.name().isBlank() ? "Drive" : node.name();
        String kind = node.type() == NodeType.FOLDER ? "folder" : "file";
        String body;
        if (invite) {
            body = """
                    Hello,

                    %s shared a %s "%s" with you in Cloud Drive.
                    Sign up with this address to open it:
                    %s/register

                    This invitation expires in %s days.
                    """.formatted(
                    owner.getNickname(),
                    kind,
                    objectName,
                    app.publicBaseUrl(),
                    sharingProperties.emailGrantTtl().toDays());
        }
        else {
            body = """
                    Hello,

                    %s shared a %s "%s" with you in Cloud Drive.
                    Open Shared with me:
                    %s/shared
                    """.formatted(owner.getNickname(), kind, objectName, app.publicBaseUrl());
        }
        try {
            mailClient.send(email, "Shared with you in Cloud Drive", body);
        }
        catch (RuntimeException ex) {
            log.error("Failed to send sharing email to {}", email, ex);
        }
    }

    private User requireConfirmedOwner(UUID ownerId) {
        User owner = users.findById(ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));
        if (owner.getEmailConfirmedAt() == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Confirm your email to share");
        }
        return owner;
    }

    private NodeRef requireOwned(UUID ownerId, UUID nodeId) {
        NodeRef node = nodes.find(nodeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND));
        if (!node.ownerId().equals(ownerId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, NOT_FOUND);
        }
        return node;
    }

    private NodeRef requireOwnedActive(UUID ownerId, UUID nodeId) {
        NodeRef node = requireOwned(ownerId, nodeId);
        if (node.status() != NodeStatus.ACTIVE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Restore the object before sharing");
        }
        return node;
    }

    private LinkResponse linkResponse(PublicLink link) {
        return new LinkResponse(link.getNodeId(), link.getToken(), url(link.getToken()), link.getCreatedAt());
    }

    private GrantResponse grantResponse(AccessGrant grant) {
        if (grant.getGranteeId() != null) {
            String nickname = users.findById(grant.getGranteeId()).map(User::getNickname).orElse(null);
            return new GrantResponse(grant.getId(), nickname);
        }
        return new GrantResponse(grant.getId(), grant.getGranteeEmail());
    }

    private String url(String token) {
        return app.publicBaseUrl() + "/s/" + token;
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}

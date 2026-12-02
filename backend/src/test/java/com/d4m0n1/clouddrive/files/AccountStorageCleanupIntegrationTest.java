package com.d4m0n1.clouddrive.files;

import static org.assertj.core.api.Assertions.assertThat;

import com.d4m0n1.clouddrive.MailTestConfiguration;
import com.d4m0n1.clouddrive.TestcontainersConfiguration;
import com.d4m0n1.clouddrive.auth.domain.User;
import com.d4m0n1.clouddrive.auth.repository.UserRepository;
import com.d4m0n1.clouddrive.auth.service.AccountDeletionService;
import com.d4m0n1.clouddrive.common.Ids;
import com.d4m0n1.clouddrive.files.domain.Node;
import com.d4m0n1.clouddrive.files.domain.StorageDeletion;
import com.d4m0n1.clouddrive.files.domain.Upload;
import com.d4m0n1.clouddrive.files.repository.NodeRepository;
import com.d4m0n1.clouddrive.files.repository.StorageDeletionRepository;
import com.d4m0n1.clouddrive.files.repository.UploadRepository;
import com.d4m0n1.clouddrive.files.service.RootFolderService;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@Import({TestcontainersConfiguration.class, MailTestConfiguration.class})
@SpringBootTest
@Transactional
class AccountStorageCleanupIntegrationTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private NodeRepository nodes;

    @Autowired
    private UploadRepository uploads;

    @Autowired
    private StorageDeletionRepository deletions;

    @Autowired
    private RootFolderService rootFolders;

    @Autowired
    private AccountDeletionService accountDeletion;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void clearData() {
        deletions.deleteAll();
        uploads.deleteAll();
        nodes.deleteAll();
        users.deleteAll();
    }

    @Test
    void deleteAccountEnqueuesFileAndUploadKeys() {
        Instant now = Instant.parse("2026-12-02T12:00:00Z");
        User user = users.saveAndFlush(new User(
                UUID.randomUUID(),
                "owner@example.com",
                "Owner",
                passwordEncoder.encode("correct-horse"),
                500_000_000L,
                now));
        Node root = rootFolders.createForUser(user.getId(), now);

        String fileKey = Ids.uuidV7().toString();
        nodes.saveAndFlush(Node.file(
                Ids.uuidV7(),
                user.getId(),
                root.getId(),
                "notes.txt",
                12L,
                "text/plain",
                fileKey,
                now));

        String uploadKey = Ids.uuidV7().toString();
        uploads.saveAndFlush(new Upload(
                Ids.uuidV7(),
                user.getId(),
                root.getId(),
                "photo.jpg",
                100L,
                "image/jpeg",
                uploadKey,
                now.plusSeconds(3600),
                now));

        accountDeletion.deleteAccount(user.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(users.findById(user.getId())).isEmpty();
        assertThat(nodes.findAll()).isEmpty();
        assertThat(uploads.findAll()).isEmpty();

        List<StorageDeletion> queued = deletions.findAll();
        assertThat(queued).extracting(StorageDeletion::getStorageKey)
                .containsExactlyInAnyOrder(fileKey, uploadKey);
        assertThat(queued).extracting(StorageDeletion::getSizeBytes)
                .containsExactlyInAnyOrder(12L, 100L);
    }
}

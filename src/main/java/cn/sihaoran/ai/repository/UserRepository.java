package cn.sihaoran.ai.repository;

import cn.sihaoran.ai.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE User u SET u.tokenUsed = u.tokenUsed + :delta WHERE u.id = :id AND :delta > 0")
    int addTokenUsed(@Param("id") Long id, @Param("delta") long delta);
}

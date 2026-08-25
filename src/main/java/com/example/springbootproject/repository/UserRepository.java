package com.example.springbootproject.repository;

import com.example.springbootproject.entity.UserEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Everything comes from JpaRepository alone (Hibernate generates the SQL).
 * Never add a @Query with nativeQuery = true in this file.
 *
 * app_user is soft deleted — the methods ending in AndDeletedAtIsNull /
 * ByDeletedAtIsNull return only users that are still active, and the service must
 * call those exclusively. The inherited findAll()/findById() also see deleted rows,
 * so keep them for admin or reporting use only.
 */
@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    List<UserEntity> findAllByDeletedAtIsNull(Sort sort);

    Optional<UserEntity> findByIdAndDeletedAtIsNull(Long id);
}

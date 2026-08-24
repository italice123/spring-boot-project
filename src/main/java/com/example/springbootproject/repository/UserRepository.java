package com.example.springbootproject.repository;

import com.example.springbootproject.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * ทุกอย่างมาจาก JpaRepository ล้วน ๆ (Hibernate เป็นคน generate SQL ให้)
 * ห้ามใส่ @Query แบบ nativeQuery = true ในไฟล์นี้
 */
@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {
}

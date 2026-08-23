package com.example.springbootproject.controller;

import com.example.springbootproject.common.ResourceNotFoundException;
import com.example.springbootproject.dto.UserDTO;
import com.example.springbootproject.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@Tag(name = "User", description = "จัดการ user (เก็บใน memory)")
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "ดึง user ทั้งหมด")
    @GetMapping
    public ResponseEntity<List<UserDTO>> findAll() {
        try {
            return new ResponseEntity<>(userService.findAll(), HttpStatus.OK);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot get all user", e);
        }
    }

    @Operation(summary = "ดึง user ตาม id")
    @GetMapping("/{id}")
    public ResponseEntity<UserDTO> findById(@PathVariable Long id) {
        try {
            return new ResponseEntity<>(userService.findUserById(id), HttpStatus.OK);
        } catch (ResourceNotFoundException e) {
            throw e;    // ปล่อยให้ GlobalExceptionHandler ตอบ 404 พร้อมเหตุผล
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot get user by id", e);
        }
    }

    @Operation(summary = "เพิ่ม user ใหม่")
    @PostMapping
    public ResponseEntity<UserDTO> create(@Valid @RequestBody UserDTO request) {
        try {
            return new ResponseEntity<>(userService.createUser(request), HttpStatus.CREATED);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Created fail", e);
        }
    }

    @Operation(summary = "แก้ไข user ทั้งก้อน")
    @PutMapping("/{id}")
    public ResponseEntity<UserDTO> update(@PathVariable Long id, @Valid @RequestBody UserDTO request) {
        try {
            return new ResponseEntity<>(userService.putUser(id, request), HttpStatus.OK);
        } catch (ResourceNotFoundException e) {
            throw e;    // ปล่อยให้ GlobalExceptionHandler ตอบ 404 พร้อมเหตุผล
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Put User fail", e);
        }
    }

    @Operation(summary = "ลบ user")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        try {
            userService.delete(id);
            return new ResponseEntity<>(HttpStatus.NO_CONTENT);   // ลบสำเร็จ ไม่มีอะไรต้องคืน
        } catch (ResourceNotFoundException e) {
            throw e;    // ปล่อยให้ GlobalExceptionHandler ตอบ 404 พร้อมเหตุผล
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Delete User fail", e);
        }
    }
}

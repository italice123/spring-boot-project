package com.example.springbootproject.service;

import com.example.springbootproject.common.ResourceNotFoundException;
import com.example.springbootproject.dto.UserDTO;
import com.example.springbootproject.entity.UserEntity;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;


@Slf4j
@Service
public class UserService {

    private static final String SEED_FILE = "data/users.json";

    private final ObjectMapper objectMapper;
    private final ModelMapper modelMapper;

    private final Map<Long, UserEntity> store = new ConcurrentHashMap<>();

    private final AtomicLong sequence = new AtomicLong();

    public UserService(ObjectMapper objectMapper, ModelMapper modelMapper) {
        this.objectMapper = objectMapper;
        this.modelMapper = modelMapper;
    }


    @PostConstruct
    public void loadSeedData() {
        try (InputStream in = new ClassPathResource(SEED_FILE).getInputStream()) {
            List<UserEntity> users = objectMapper.readValue(in, new TypeReference<List<UserEntity>>() {});
            users.forEach(user -> store.put(user.getId(), user));
            sequence.set(store.keySet().stream().mapToLong(Long::longValue).max().orElse(0L));
            log.info("Loaded {} users from {}, next id = {}", store.size(), SEED_FILE, sequence.get() + 1);
        } catch (IOException e) {
            log.error("Load seed data from {} fail", SEED_FILE, e);
            throw new IllegalStateException("โหลดข้อมูลตั้งต้นจาก " + SEED_FILE + " ไม่สำเร็จ", e);
        }
    }

    public List<UserDTO> findAll(){
        try {
            List<UserDTO> users = store.values().stream()
                    .sorted(Comparator.comparing(UserEntity::getId))
                    .map(user -> modelMapper.map(user, UserDTO.class))
                    .toList();
            log.info("UserService.findAll(): Find all user success, total = {}", users.size());
            return users;
        } catch (Exception e) {
            log.error("UserService.findAll(): Cannot get all user", e);
            throw new RuntimeException("Cannot get all user", e);
        }
    }

    public UserDTO findUserById(long id){
        try {
            UserDTO user = modelMapper.map(requireUser(id), UserDTO.class);
            log.info("UserService.findUserById(): Find user by id = {} success", id);
            return user;
        } catch (ResourceNotFoundException e) {
            log.error("UserService.findUserById(): User id = {} not found", id);
            throw e;
        } catch (Exception e) {
            log.error("UserService.findUserById(): Cannot get user by id = {}", id, e);
            throw new RuntimeException("Cannot get user by id", e);
        }
    }

    public UserDTO createUser(UserDTO request){
        try {
            UserEntity user = modelMapper.map(request, UserEntity.class);
            // id เป็นของ service เสมอ ที่ client ส่งมาโยนทิ้ง
            user.setId(sequence.incrementAndGet());
            store.put(user.getId(), user);
            log.info("UserService.createUser(): Create user success, id = {}", user.getId());
            return modelMapper.map(user, UserDTO.class);
        } catch (Exception e) {
            log.error("UserService.createUser(): Created fail, username = {}", request.getUsername(), e);
            throw new RuntimeException("Created fail", e);
        }
    }

    /** แทนที่ข้อมูลทั้งก้อน (PUT) — field ที่ไม่ส่งมาจะกลายเป็น null */
    public UserDTO putUser(long id, UserDTO request){
        try {
            requireUser(id);
            UserEntity user = modelMapper.map(request, UserEntity.class);
            user.setId(id);
            store.put(id, user);
            log.info("UserService.putUser(): Put user id = {} success", id);
            return modelMapper.map(user, UserDTO.class);
        } catch (ResourceNotFoundException e) {
            log.error("UserService.putUser(): User id = {} not found", id);
            throw e;
        } catch (Exception e) {
            log.error("UserService.putUser(): Put User fail, id = {}", id, e);
            throw new RuntimeException("Put User fail", e);
        }
    }

    public void delete(long id) {
        try {
            if (store.remove(id) == null) {
                throw new ResourceNotFoundException("ไม่พบ user id " + id);
            }
            log.info("UserService.delete(): Delete user id = {} success", id);
        } catch (ResourceNotFoundException e) {
            log.error("UserService.delete(): User id = {} not found", id);
            throw e;
        } catch (Exception e) {
            log.error("UserService.delete(): Delete User fail, id = {}", id, e);
            throw new RuntimeException("Delete User fail", e);
        }
    }

    private UserEntity requireUser(long id) {
        UserEntity user = store.get(id);
        if (user == null) {
            throw new ResourceNotFoundException("ไม่พบ user id " + id);
        }
        return user;
    }


}

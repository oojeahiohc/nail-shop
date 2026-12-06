package com.nailshop.mapper;

import com.nailshop.domain.User;
import com.nailshop.dto.settings.Assignee;
import com.nailshop.dto.settings.UserAccount;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserMapper {

    // 로그인 인증용 사용자 조회 (비밀번호 해시 포함)
    User findByUsername(@Param("username") String username);

    // 전체 사용자 수 조회 (초기 관리자 생성 여부 판단)
    long count();

    // 예약 담당자 목록 조회
    List<Assignee> findAssignees();

    // 전체 사용자 계정 목록 조회
    List<UserAccount> findAllAccounts();

    // 사용자 행 잠금 및 조회 (동시 권한 변경 제어)
    List<UserAccount> lockAccounts();

    // 사용자 ID로 계정 정보 조회
    UserAccount findAccountById(@Param("id") Long id);

    // 로그인 아이디로 계정 정보 조회
    UserAccount findAccountByUsername(@Param("username") String username);

    // 신규 사용자 계정 등록
    int insert(@Param("username") String username,
            @Param("passwordHash") String passwordHash,
            @Param("name") String name,
            @Param("role") String role);

    // 사용자 계정 정보, 권한 및 비밀번호 수정
    int updateAccount(@Param("id") Long id,
            @Param("username") String username,
            @Param("name") String name,
            @Param("role") String role,
            @Param("passwordHash") String passwordHash);
    
    // 동일 담당자의 동시 예약 등록을 방지하기 위한 행 잠금
    Long lockStaff(@Param("id") Long id);
}
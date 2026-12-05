package com.nailshop.service;

import com.nailshop.dto.settings.Assignee;
import com.nailshop.dto.settings.UserAccount;
import com.nailshop.dto.settings.UserRequest;
import com.nailshop.exception.ApiException;
import com.nailshop.mapper.UserMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.nailshop.domain.ServiceItem;
import com.nailshop.domain.MembershipProduct;
import com.nailshop.dto.settings.ServiceRequest;
import com.nailshop.dto.settings.MembershipProductRequest;
import com.nailshop.mapper.ServiceMapper;
import com.nailshop.mapper.MembershipMapper;

@Service
public class SettingsService {

	private final UserMapper userMapper;
	private final PasswordEncoder passwordEncoder;
	private final SessionRegistry sessionRegistry;
	private final ServiceMapper serviceMapper;
	private final MembershipMapper membershipMapper;

	public SettingsService(UserMapper userMapper, PasswordEncoder passwordEncoder, SessionRegistry sessionRegistry,
			ServiceMapper serviceMapper, MembershipMapper membershipMapper) {
		this.userMapper = userMapper;
		this.passwordEncoder = passwordEncoder;
		this.sessionRegistry = sessionRegistry;
		this.serviceMapper = serviceMapper;
		this.membershipMapper = membershipMapper;
	}

	// 예약 담당자 목록 조회
	public List<Assignee> getAssignees() {
		return userMapper.findAssignees();
	}

	// 전체 사용자 계정 목록 조회
	public List<UserAccount> getUsers() {
		return userMapper.findAllAccounts();
	}

	// 신규 사용자 계정 등록
	@Transactional
	public UserAccount createUser(UserRequest request) {
		// 트랜잭션 시작

		// 비밀번호 검증 및 BCrypt 해시 생성
		String hash = encodePassword(request.password(), true);
		String username = request.username().strip();

		// 신규 계정 저장
		try {
			userMapper.insert(username, hash, request.name().strip(), request.role());
		} catch (DuplicateKeyException e) {
			// 아이디 중복 시 예외 발생 및 롤백
			throw new ApiException(409, "DUPLICATE_USERNAME", "이미 사용 중인 아이디입니다.");
		}

		// 등록된 계정 정보 조회 및 반환
		return userMapper.findAccountByUsername(username);

	} // 정상 종료 시 커밋

	// 사용자 계정 정보 및 권한 수정
	@Transactional
	public UserAccount updateUser(Long id, UserRequest request) {
		// 1. 트랜잭션 시작

		// 2. 전체 사용자 행 조회 및 잠금 (FOR UPDATE)
		var accounts = userMapper.lockAccounts();

		// 3. 수정 대상 계정 조회, 존재하지 않으면 롤백
		var current = accounts.stream().filter(account -> account.id().equals(id)).findFirst()
				.orElseThrow(() -> new ApiException(404, "NOT_FOUND", "사용자 계정이 없습니다."));

		// 4. 기존 권한과 변경할 권한 비교
		boolean roleChanged = !current.role().equals(request.role());

		// 기존 관리자 계정의 권한을 변경하는 경우
		if (roleChanged && "ADMIN".equals(current.role())) {

			// 현재 관리자 수 확인
			long admins = accounts.stream().filter(account -> "ADMIN".equals(account.role())).count();

			// 마지막 관리자 권한 변경 차단 및 롤백
			if (admins == 1) {
				throw new ApiException(409, "LAST_ADMIN", "마지막 관리자 계정의 권한은 변경할 수 없습니다.");
			}
		}

		// 5. 비밀번호 검증 및 해시 생성 (미입력 시 null)
		String hash = encodePassword(request.password(), false);

		// 6. 사용자 계정 정보 수정
		try {
			userMapper.updateAccount(id, request.username().strip(), request.name().strip(), request.role(), hash);
		} catch (DuplicateKeyException e) {
			// 아이디 중복 시 예외 발생 및 롤백
			throw new ApiException(409, "DUPLICATE_USERNAME", "이미 사용 중인 아이디입니다.");
		}

		// 7. 권한 변경 시 기존 로그인 세션 조회
		if (roleChanged) {
			var sessions = sessionRegistry.getAllSessions(id, false);

			// 커밋 성공 후 실행할 작업 등록
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					// 10. 커밋 성공 후 기존 세션 만료 처리
					sessions.forEach(SessionInformation::expireNow);
				}
			});
		}

		// 8. 수정된 계정 정보 조회 및 반환
		return userMapper.findAccountById(id);

	} // 9. 트랜잭션 커밋 및 행 잠금 해제

	// 비밀번호 입력값 검증 및 BCrypt 해시 생성
	private String encodePassword(String password, boolean required) {

		// 비밀번호 미입력 확인
		if (password == null || password.isEmpty()) {
			if (required) {
				// 신규 등록 시 비밀번호 필수
				throw new ApiException(400, "INVALID_INPUT", "비밀번호를 입력해 주세요.");
			}

			// 계정 수정 시 기존 비밀번호 유지
			return null;
		}

		// 공백으로만 구성된 비밀번호 및 BCrypt 72바이트 제한 검증
		if (password.isBlank() || password.getBytes(StandardCharsets.UTF_8).length > 72) {
			throw new ApiException(400, "INVALID_INPUT", "비밀번호 입력값을 확인해 주세요.");
		}

		// 평문 비밀번호를 BCrypt 해시로 변환
		return passwordEncoder.encode(password);
	}

	// 전체 시술 항목 목록 조회
	public List<ServiceItem> getServices() {
		return serviceMapper.findAll();
	}

	// 신규 시술 항목 등록
	@Transactional
	public ServiceItem createService(ServiceRequest request) {
		// 트랜잭션 시작

		// 시술명 앞뒤 공백 제거
		String name = request.name().strip();

		// 신규 시술 항목 저장
		try {
			serviceMapper.insert(name, request.price(), request.durationMinutes());
		} catch (DuplicateKeyException e) {
			// 시술명 중복 시 예외 발생 및 롤백
			throw new ApiException(409, "DUPLICATE_SERVICE_NAME", "이미 등록된 시술명입니다.");
		}

		// 등록된 시술 정보 및 자동 생성된 ID 조회
		return serviceMapper.findByName(name);

	} // 정상 종료 시 커밋

	// 기존 시술 항목 수정
	@Transactional
	public ServiceItem updateService(Long id, ServiceRequest request) {
		// 트랜잭션 시작

		// 시술명, 가격, 소요 시간 수정
		try {
			serviceMapper.update(id, request.name().strip(), request.price(), request.durationMinutes());
		} catch (DuplicateKeyException e) {
			// 시술명 중복 시 예외 발생 및 롤백
			throw new ApiException(409, "DUPLICATE_SERVICE_NAME", "이미 등록된 시술명입니다.");
		}

		// 수정된 시술 항목 조회
		var saved = serviceMapper.findById(id);

		// 수정 대상이 존재하지 않으면 예외 발생 및 롤백
		if (saved == null) {
			throw new ApiException(404, "NOT_FOUND", "시술 항목이 없습니다.");
		}

		// 수정된 시술 정보 반환
		return saved;

	} // 정상 종료 시 커밋

	// 전체 회원권 상품 목록 조회
	public List<MembershipProduct> getMembershipProducts() {
		return membershipMapper.findAllProducts();
	}

	// 신규 회원권 상품 등록
	@Transactional
	public MembershipProduct createMembershipProduct(MembershipProductRequest request) {
		// 트랜잭션 시작

		// 상품명 앞뒤 공백 제거
		String name = request.name().strip();

		// 신규 회원권 상품 저장
		try {
			membershipMapper.insertProduct(name, request.price(), request.bonusAmount());
		} catch (DuplicateKeyException e) {
			// 상품명 중복 시 예외 발생 및 롤백
			throw new ApiException(409, "DUPLICATE_PRODUCT_NAME", "이미 등록된 회원권 상품명입니다.");
		}

		// 등록된 상품 정보 및 자동 생성된 ID 조회
		return membershipMapper.findProductByName(name);

	} // 정상 종료 시 커밋

	// 기존 회원권 상품 수정
	@Transactional
	public MembershipProduct updateMembershipProduct(Long id, MembershipProductRequest request) {
		// 트랜잭션 시작

		// 상품명, 판매 금액, 추가 적립액 수정
		try {
			membershipMapper.updateProduct(id, request.name().strip(), request.price(), request.bonusAmount());
		} catch (DuplicateKeyException e) {
			// 상품명 중복 시 예외 발생 및 롤백
			throw new ApiException(409, "DUPLICATE_PRODUCT_NAME", "이미 등록된 회원권 상품명입니다.");
		}

		// 수정된 회원권 상품 조회
		var saved = membershipMapper.findProductById(id);

		// 수정 대상이 존재하지 않으면 예외 발생 및 롤백
		if (saved == null) {
			throw new ApiException(404, "NOT_FOUND", "회원권 상품이 없습니다.");
		}

		// 수정된 회원권 상품 정보 반환
		return saved;

	} // 정상 종료 시 커밋

}
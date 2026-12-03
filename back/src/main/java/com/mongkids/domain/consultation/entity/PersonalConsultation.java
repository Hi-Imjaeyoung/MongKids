package com.mongkids.domain.consultation.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "personal_consultation")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PersonalConsultation extends Consultation {

	@Column(nullable = false, length = 50)
	private String guardianName;

	// 아이 1~3명 (2026-12-03 이전 신청은 1명을 옮겨 담았다)
	@OneToMany(mappedBy = "consultation", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sortOrder ASC")
	private List<PersonalConsultationChild> children = new ArrayList<>();

	@Column(nullable = false, length = 255)
	private String address;

	// 희망 수업 일정 ("월·일 오후 4시 이후"). 기관 상담과 같은 형태. 2026-12-03 이전 신청은 NULL
	@Column(length = 255)
	private String preferredSchedule;

	@Column(columnDefinition = "TEXT")
	private String temperament;

	@Column(columnDefinition = "TEXT")
	private String favoritePlay;

	@Column(columnDefinition = "TEXT")
	private String favoriteCharacter;

	@Column(columnDefinition = "TEXT")
	private String healthNote;

	private LocalDateTime healthAgreedAt;

	@Column(columnDefinition = "TEXT")
	private String motivation;

	@Builder
	private PersonalConsultation(String phone, LocalDateTime privacyAgreedAt, String guardianName,
		List<PersonalConsultationChild.ChildInfo> children, String address, String preferredSchedule,
		String temperament, String favoritePlay, String favoriteCharacter,
		String healthNote, LocalDateTime healthAgreedAt, String motivation) {
		super(ConsultationType.PERSONAL, phone, privacyAgreedAt);
		this.guardianName = guardianName;
		if (children != null) {
			children.forEach(this::addChild);
		}
		this.address = address;
		this.preferredSchedule = preferredSchedule;
		this.temperament = temperament;
		this.favoritePlay = favoritePlay;
		this.favoriteCharacter = favoriteCharacter;
		this.healthNote = healthNote;
		this.healthAgreedAt = healthAgreedAt;
		this.motivation = motivation;
	}

	// 넣은 순서가 표시 순서다
	private void addChild(PersonalConsultationChild.ChildInfo info) {
		children.add(new PersonalConsultationChild(this, children.size(), info));
	}
}

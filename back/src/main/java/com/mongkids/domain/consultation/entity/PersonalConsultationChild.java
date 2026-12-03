package com.mongkids.domain.consultation.entity;

import java.time.LocalDate;

import com.mongkids.global.common.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 개인 상담 신청의 아이 (FR-002). 신청 1건에 1~3명, 입력한 순서대로 저장한다.
 * 생년월일과 개월 수는 둘 중 정확히 하나만 저장한다 (Service 검증).
 */
@Entity
@Table(name = "personal_consultation_child")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PersonalConsultationChild extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "consultation_id", nullable = false)
	private PersonalConsultation consultation;

	@Column(nullable = false)
	private int sortOrder;

	@Column(nullable = false, length = 50)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "varchar(10)")
	private Gender gender;

	private LocalDate birthDate;

	private Integer ageMonths;

	@Column(nullable = false)
	private boolean attendsDaycare;

	PersonalConsultationChild(PersonalConsultation consultation, int sortOrder, ChildInfo info) {
		this.consultation = consultation;
		this.sortOrder = sortOrder;
		this.name = info.name();
		this.gender = info.gender();
		this.birthDate = info.birthDate();
		this.ageMonths = info.ageMonths();
		this.attendsDaycare = info.attendsDaycare();
	}

	/**
	 * 아이 한 명의 입력값. 신청을 만들 때 넘긴다.
	 */
	public record ChildInfo(String name, Gender gender, LocalDate birthDate, Integer ageMonths,
		boolean attendsDaycare) {
	}
}

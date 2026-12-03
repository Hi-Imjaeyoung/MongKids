import { useEffect, useRef, useState } from 'react'
import { createPersonalConsultation } from '../../api/consultations'
import { ApiError } from '../../api/client'
import Button from '../common/Button'
import { ChipGroup, FieldError } from './ConsultationFormParts'
import {
  childGenders,
  consultationDone,
  daycareOptions,
  healthNotice,
  personalConsultation,
  personalConsultationFields,
  personalConsultationRules,
  personalFieldErrorMessages,
  personalPreferredDays,
  personalPrivacyNotice,
  personalStoryFields,
} from '../../data/consultationContent'
import './InstitutionConsultationModal.css'
import './PersonalConsultationModal.css'

// 아이 한 명의 입력 칸. 생년월일/개월 수 전환도 아이마다 따로 둔다
function emptyChild() {
  return { name: '', gender: '', ageByBirth: true, birthDate: '', ageMonths: '', attendsDaycare: null }
}

const initialForm = {
  guardianName: '',
  phoneMiddle: '',
  phoneLast: '',
  children: [emptyChild()],
  address: '',
  preferredDays: [],
  preferredTime: '',
  temperament: '',
  favoritePlay: '',
  favoriteCharacter: '',
  healthNote: '',
  motivation: '',
  privacyAgreed: false,
  healthAgreed: false,
}

// 서버 필드 오류가 이 항목이면 1단계로 돌아가 보여 준다. 아이 항목은 children[0].name 꼴로 온다
const STEP_ONE_FIELDS = ['guardianName', 'phone', 'children', 'address', 'preferredDays', 'preferredTime']
const CHILD_FIELD = /^children\[(\d+)\]\.(\w+)$/

function isStepOneField(field) {
  return STEP_ONE_FIELDS.some((name) => field === name || field.startsWith(`${name}[`))
}

const PHONE_PART = /^\d{4}$/

function today() {
  // YYYY-MM-DD (로컬 날짜)
  return new Date().toLocaleDateString('sv-SE')
}

function onlyDigits(value, max) {
  return value.replace(/\D/g, '').slice(0, max)
}

function isValidAgeMonths(value) {
  const months = Number(value)
  return value !== '' && Number.isInteger(months)
    && months >= personalConsultationRules.ageMonthsMin && months <= personalConsultationRules.ageMonthsMax
}

function isValidAge(child) {
  if (child.ageByBirth) return child.birthDate !== '' && child.birthDate <= today()
  return isValidAgeMonths(child.ageMonths)
}

function isValidChild(child) {
  return child.name.trim() !== '' && child.gender !== '' && isValidAge(child) && child.attendsDaycare !== null
}

function hasHealthNote(form) {
  return form.healthNote.trim() !== ''
}

// 1단계 필수 항목 (FR-002)
function canGoNext(form) {
  return (
    form.guardianName.trim() !== '' &&
    PHONE_PART.test(form.phoneMiddle) &&
    PHONE_PART.test(form.phoneLast) &&
    form.children.every(isValidChild) &&
    form.address.trim() !== '' &&
    form.preferredDays.length > 0 &&
    form.preferredTime.trim() !== ''
  )
}

// 개인정보 동의는 필수, 건강 메모를 적었으면 건강정보 동의도 필수 (FR-023)
function canSubmit(form) {
  return canGoNext(form) && form.privacyAgreed && (!hasHealthNote(form) || form.healthAgreed)
}

function toRequest(form) {
  const text = (value) => value.trim() || null
  return {
    guardianName: form.guardianName.trim(),
    phone: `${personalConsultationFields.phone.prefix}${form.phoneMiddle}${form.phoneLast}`,
    children: form.children.map((child) => ({
      name: child.name.trim(),
      gender: child.gender,
      birthDate: child.ageByBirth ? child.birthDate : null,
      ageMonths: child.ageByBirth ? null : Number(child.ageMonths),
      attendsDaycare: child.attendsDaycare,
    })),
    address: form.address.trim(),
    preferredDays: form.preferredDays,
    preferredTime: form.preferredTime.trim(),
    temperament: text(form.temperament),
    favoritePlay: text(form.favoritePlay),
    favoriteCharacter: text(form.favoriteCharacter),
    healthNote: text(form.healthNote),
    motivation: text(form.motivation),
    privacyAgreed: form.privacyAgreed,
    healthAgreed: hasHealthNote(form) && form.healthAgreed,
  }
}

function NoticeBox({ notice, checked, onChange, className = '' }) {
  return (
    <div className={`consult-modal__privacy ${className}`}>
      <strong className="consult-modal__privacy-title">{notice.title}</strong>
      <dl className="consult-modal__privacy-list">
        {notice.items.map((item) => (
          <div key={item.term} className="consult-modal__privacy-item">
            <dt>{item.term}</dt>
            <dd>{item.description}</dd>
          </div>
        ))}
      </dl>
      <p className="consult-modal__hint">{notice.refusal}</p>
      <label className="consult-modal__agree">
        <input type="checkbox" checked={checked} onChange={(event) => onChange(event.target.checked)} />
        {notice.agree} <span className="consult-modal__required">{notice.required}</span>
      </label>
    </div>
  )
}

// 개인 상담 신청 모달 (SCR-010, FR-002). 비회원도 신청할 수 있다 (FR-003)
function PersonalConsultationModal({ onClose }) {
  const [form, setForm] = useState(initialForm)
  const [step, setStep] = useState(1)
  const [activeChild, setActiveChild] = useState(0)
  const [fieldErrors, setFieldErrors] = useState({})
  // 서버가 돌려준 아이별 오류. { 0: { name: '...' } } 꼴
  const [childErrors, setChildErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [done, setDone] = useState(false)
  const overlayRef = useRef(null)
  const phoneLastRef = useRef(null)

  useEffect(() => {
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') onClose()
    }
    document.addEventListener('keydown', handleKeyDown)
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', handleKeyDown)
      document.body.style.overflow = ''
    }
  }, [onClose])

  // 단계가 바뀌면 모달 맨 위부터 보여 준다
  useEffect(() => {
    overlayRef.current?.scrollTo(0, 0)
  }, [step, done])

  const update = (field, value) => {
    setForm((current) => ({ ...current, [field]: value }))
    setFieldErrors((current) => ({ ...current, [field]: undefined }))
  }

  const updatePhone = (field, value) => {
    setForm((current) => ({ ...current, [field]: value }))
    setFieldErrors((current) => ({ ...current, phone: undefined }))
  }

  // 가운데 칸에 번호 전체를 붙여 넣어도 두 칸으로 나눠 담는다
  const handlePhoneMiddle = (value) => {
    let digits = value.replace(/\D/g, '')
    if (digits.length === 11 && digits.startsWith(personalConsultationFields.phone.prefix)) digits = digits.slice(3)
    const { phonePartLength } = personalConsultationRules
    updatePhone('phoneMiddle', digits.slice(0, phonePartLength))
    if (digits.length > phonePartLength) updatePhone('phoneLast', digits.slice(phonePartLength, phonePartLength * 2))
    if (digits.length >= phonePartLength) phoneLastRef.current?.focus()
  }

  // 요일 칩은 누를 때마다 넣고 뺀다. 순서는 서버가 요일 순으로 정리한다
  const toggleDay = (value) => {
    update('preferredDays', form.preferredDays.includes(value)
      ? form.preferredDays.filter((item) => item !== value)
      : [...form.preferredDays, value])
  }

  const clearChildError = (index, ...fields) => {
    setChildErrors((current) => {
      if (!current[index]) return current
      const next = { ...current[index] }
      fields.forEach((field) => delete next[field])
      return { ...current, [index]: next }
    })
  }

  const updateChild = (field, value) => {
    setForm((current) => ({
      ...current,
      children: current.children.map((child, index) => (index === activeChild ? { ...child, [field]: value } : child)),
    }))
    clearChildError(activeChild, field)
    setFieldErrors((current) => ({ ...current, children: undefined }))
  }

  const toggleAgeMode = () => {
    updateChild('ageByBirth', !form.children[activeChild].ageByBirth)
    clearChildError(activeChild, 'birthDate', 'ageMonths')
  }

  const addChild = () => {
    if (form.children.length >= personalConsultationRules.childrenMax) return
    setForm((current) => ({ ...current, children: [...current.children, emptyChild()] }))
    setActiveChild(form.children.length)
  }

  // 지운 탭 뒤의 오류는 한 칸씩 당긴다
  const removeChild = (removed) => {
    if (form.children.length <= 1) return
    setForm((current) => ({ ...current, children: current.children.filter((_, index) => index !== removed) }))
    setChildErrors((current) => Object.fromEntries(
      Object.entries(current)
        .filter(([index]) => Number(index) !== removed)
        .map(([index, errors]) => [Number(index) > removed ? Number(index) - 1 : Number(index), errors]),
    ))
    setActiveChild((current) => (current >= removed ? Math.max(0, current - 1) : current))
  }

  const handleNext = (event) => {
    event.preventDefault()
    if (canGoNext(form)) setStep(2)
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (!canSubmit(form) || submitting) return

    setSubmitting(true)
    setError('')
    try {
      await createPersonalConsultation(toRequest(form))
      setDone(true)
    } catch (caught) {
      if (caught instanceof ApiError && caught.fieldErrors.length > 0) {
        const messageOf = (field) => personalFieldErrorMessages[field] ?? personalFieldErrorMessages.default
        const nextFieldErrors = {}
        const nextChildErrors = {}
        caught.fieldErrors.forEach(({ field }) => {
          const match = CHILD_FIELD.exec(field)
          if (!match) {
            nextFieldErrors[field] = messageOf(field)
            return
          }
          const [, index, name] = match
          nextChildErrors[index] = { ...nextChildErrors[index], [name]: messageOf(name) }
        })
        setFieldErrors(nextFieldErrors)
        setChildErrors(nextChildErrors)
        const firstChild = Object.keys(nextChildErrors).map(Number).sort()[0]
        if (firstChild !== undefined) setActiveChild(firstChild)
        if (caught.fieldErrors.some(({ field }) => isStepOneField(field))) setStep(1)
      } else {
        setError(personalConsultation.errorMessage)
      }
    } finally {
      setSubmitting(false)
    }
  }

  const {
    optional, guardianName, phone, children, childName, childGender, childAge, address, attendsDaycare, schedule,
  } = personalConsultationFields
  const child = form.children[activeChild]
  const errors = childErrors[activeChild] ?? {}
  const monthsError = errors.ageMonths
    ?? (!child.ageByBirth && child.ageMonths !== '' && !isValidAgeMonths(child.ageMonths)
      ? personalFieldErrorMessages.ageMonths : undefined)
  // 서버 오류가 있거나, 보고 있지 않은 탭인데 덜 적었으면 탭에 표시를 단다
  const isIncomplete = (item, index) => Object.keys(childErrors[index] ?? {}).length > 0
    || (index !== activeChild && !isValidChild(item))
  const showHealthNotice = hasHealthNote(form)

  return (
    <div className="consult-modal" ref={overlayRef} onClick={onClose}>
      <div
        className={`consult-modal__dialog consult-modal__dialog--personal ${done ? 'consult-modal__dialog--done' : ''}`}
        role="dialog"
        aria-modal="true"
        aria-labelledby="personal-consult-title"
        onClick={(event) => event.stopPropagation()}
      >
        <button type="button" className="consult-modal__close" aria-label="닫기" onClick={onClose}>
          ✕
        </button>

        {done ? (
          <div className="consult-modal__done">
            <span className="consult-modal__done-icon" aria-hidden="true">✓</span>
            <h2 id="personal-consult-title" className="consult-modal__title">{consultationDone.title}</h2>
            <p className="consult-modal__description consult-modal__description--lines">
              {consultationDone.description.map((line) => (
                <span key={line}>{line}</span>
              ))}
            </p>
            <Button variant="blue" size="lg" className="consult-modal__submit" onClick={onClose}>
              {consultationDone.confirm}
            </Button>
          </div>
        ) : (
          <>
            <div className="consult-modal__head">
              <span className="consult-modal__badge">{personalConsultation.badge}</span>
              <h2 id="personal-consult-title" className="consult-modal__title">
                {step === 1 ? personalConsultation.title : personalConsultation.storyTitle}
              </h2>
              <p className="consult-modal__description">
                {step === 1 ? personalConsultation.description : personalConsultation.storyDescription}
              </p>
            </div>

            <ol className="consult-steps" aria-label="신청 단계">
              {personalConsultation.steps.map((label, index) => (
                <li
                  key={label}
                  className={`consult-steps__item ${index + 1 <= step ? 'consult-steps__item--reached' : ''} ${index + 1 === step ? 'consult-steps__item--current' : ''}`}
                  aria-current={index + 1 === step ? 'step' : undefined}
                >
                  <span className="consult-steps__bar" aria-hidden="true" />
                  {index + 1} {label}
                </li>
              ))}
            </ol>

            {step === 1 ? (
              <form className="consult-modal__form" onSubmit={handleNext} noValidate>
                <div className="consult-modal__row">
                  <div className="consult-modal__field">
                    <label htmlFor="personal-guardian" className="consult-modal__label">
                      {guardianName.label} <span className="consult-modal__required">*</span>
                    </label>
                    <input
                      id="personal-guardian"
                      className="consult-modal__input"
                      maxLength={personalConsultationRules.nameMax}
                      autoComplete="name"
                      placeholder={guardianName.placeholder}
                      value={form.guardianName}
                      onChange={(event) => update('guardianName', event.target.value)}
                    />
                    <FieldError message={fieldErrors.guardianName} />
                  </div>

                  <fieldset className="consult-modal__field">
                    <legend className="consult-modal__label">
                      {phone.label} <span className="consult-modal__required">*</span>
                    </legend>
                    <div className="consult-phone">
                      <span className="consult-phone__prefix">{phone.prefix}</span>
                      <span className="consult-phone__dash" aria-hidden="true">-</span>
                      <input
                        className={`consult-modal__input consult-phone__part ${fieldErrors.phone ? 'consult-modal__input--error' : ''}`}
                        aria-label={phone.middleLabel}
                        inputMode="numeric"
                        placeholder={phone.middlePlaceholder}
                        value={form.phoneMiddle}
                        aria-invalid={Boolean(fieldErrors.phone)}
                        onChange={(event) => handlePhoneMiddle(event.target.value)}
                      />
                      <span className="consult-phone__dash" aria-hidden="true">-</span>
                      <input
                        ref={phoneLastRef}
                        className={`consult-modal__input consult-phone__part ${fieldErrors.phone ? 'consult-modal__input--error' : ''}`}
                        aria-label={phone.lastLabel}
                        inputMode="numeric"
                        placeholder={phone.lastPlaceholder}
                        value={form.phoneLast}
                        aria-invalid={Boolean(fieldErrors.phone)}
                        onChange={(event) => updatePhone('phoneLast', onlyDigits(event.target.value, personalConsultationRules.phonePartLength))}
                      />
                    </div>
                    <p className="consult-modal__hint">{phone.hint}</p>
                    <FieldError message={fieldErrors.phone} />
                  </fieldset>
                </div>

                <fieldset className="consult-modal__field consult-children">
                  <legend className="consult-modal__label">
                    {children.label} <span className="consult-modal__required">*</span>
                  </legend>
                  <div className="consult-children__tabs" role="tablist" aria-label={children.tabsLabel}>
                    {form.children.map((item, index) => (
                      <button
                        key={index}
                        id={`personal-child-tab-${index}`}
                        type="button"
                        role="tab"
                        className={`consult-children__tab ${index === activeChild ? 'consult-children__tab--active' : ''}`}
                        aria-selected={index === activeChild}
                        aria-controls="personal-child-panel"
                        onClick={() => setActiveChild(index)}
                      >
                        {children.tabLabel(index)}
                        {isIncomplete(item, index) && (
                          <span className="consult-children__mark" role="img" aria-label={children.incomplete}>!</span>
                        )}
                      </button>
                    ))}
                    {form.children.length < personalConsultationRules.childrenMax && (
                      <button type="button" className="consult-children__add" onClick={addChild}>
                        {children.add}
                      </button>
                    )}
                  </div>
                  <p className="consult-modal__hint">{children.hint}</p>
                  <FieldError message={fieldErrors.children} />

                  <div
                    id="personal-child-panel"
                    className="consult-children__panel"
                    role="tabpanel"
                    aria-labelledby={`personal-child-tab-${activeChild}`}
                  >
                    <div className="consult-modal__row">
                      <div className="consult-modal__field">
                        <label htmlFor="personal-child" className="consult-modal__label">
                          {childName.label} <span className="consult-modal__required">*</span>
                        </label>
                        <input
                          id="personal-child"
                          className="consult-modal__input"
                          maxLength={personalConsultationRules.nameMax}
                          placeholder={childName.placeholder}
                          value={child.name}
                          onChange={(event) => updateChild('name', event.target.value)}
                        />
                        <FieldError message={errors.name} />
                      </div>

                      <fieldset className="consult-modal__field">
                        <legend className="consult-modal__label">
                          {childGender.label} <span className="consult-modal__required">*</span>
                        </legend>
                        <ChipGroup
                          options={childGenders}
                          selected={child.gender}
                          onToggle={(value) => updateChild('gender', value)}
                        />
                        <FieldError message={errors.gender} />
                      </fieldset>
                    </div>

                    <div className="consult-modal__field">
                      <div className="consult-age__head">
                        <label htmlFor="personal-age" className="consult-modal__label">
                          {child.ageByBirth ? childAge.birthLabel : childAge.monthsLabel} <span className="consult-modal__required">*</span>
                        </label>
                        <button type="button" className="consult-age__switch" onClick={toggleAgeMode}>
                          {child.ageByBirth ? childAge.toMonths : childAge.toBirth}
                        </button>
                      </div>
                      {child.ageByBirth ? (
                        <input
                          id="personal-age"
                          className="consult-modal__input"
                          type="date"
                          max={today()}
                          value={child.birthDate}
                          onChange={(event) => updateChild('birthDate', event.target.value)}
                        />
                      ) : (
                        <div className="consult-modal__count">
                          <input
                            id="personal-age"
                            className="consult-modal__input consult-modal__input--count"
                            type="number"
                            inputMode="numeric"
                            min={personalConsultationRules.ageMonthsMin}
                            max={personalConsultationRules.ageMonthsMax}
                            placeholder="0"
                            value={child.ageMonths}
                            onChange={(event) => updateChild('ageMonths', event.target.value)}
                          />
                          <span>{childAge.monthsUnit}</span>
                        </div>
                      )}
                      <p className="consult-modal__hint">{childAge.hint}</p>
                      <FieldError message={child.ageByBirth ? errors.birthDate : monthsError} />
                    </div>

                    <fieldset className="consult-modal__field">
                      <legend className="consult-modal__label">
                        {attendsDaycare.label} <span className="consult-modal__required">*</span>
                      </legend>
                      <ChipGroup
                        options={daycareOptions}
                        selected={child.attendsDaycare}
                        onToggle={(value) => updateChild('attendsDaycare', value)}
                      />
                      <FieldError message={errors.attendsDaycare} />
                    </fieldset>

                    {form.children.length > 1 && (
                      <button
                        type="button"
                        className="consult-children__remove"
                        aria-label={children.remove(activeChild)}
                        onClick={() => removeChild(activeChild)}
                      >
                        {children.removeText}
                      </button>
                    )}
                  </div>
                </fieldset>

                <div className="consult-modal__field">
                  <label htmlFor="personal-address" className="consult-modal__label">
                    {address.label} <span className="consult-modal__required">*</span>
                  </label>
                  <input
                    id="personal-address"
                    className="consult-modal__input"
                    maxLength={personalConsultationRules.addressMax}
                    autoComplete="street-address"
                    placeholder={address.placeholder}
                    value={form.address}
                    onChange={(event) => update('address', event.target.value)}
                  />
                  <p className="consult-modal__hint">{address.hint}</p>
                  <FieldError message={fieldErrors.address} />
                </div>

                <fieldset className="consult-modal__field consult-schedule">
                  <legend className="consult-modal__label">
                    {schedule.label} <span className="consult-modal__required">*</span>
                  </legend>
                  <ChipGroup
                    options={personalPreferredDays}
                    selected={form.preferredDays}
                    onToggle={toggleDay}
                  />
                  <input
                    className="consult-modal__input"
                    aria-label={schedule.timeLabel}
                    maxLength={personalConsultationRules.preferredTimeMax}
                    placeholder={schedule.timePlaceholder}
                    value={form.preferredTime}
                    onChange={(event) => update('preferredTime', event.target.value)}
                  />
                  <FieldError message={fieldErrors.preferredDays ?? fieldErrors.preferredTime} />
                </fieldset>

                <Button
                  variant="blue"
                  size="lg"
                  type="submit"
                  className="consult-modal__submit"
                  disabled={!canGoNext(form)}
                >
                  {personalConsultation.next}
                </Button>
              </form>
            ) : (
              <form className="consult-modal__form" onSubmit={handleSubmit} noValidate>
                {personalStoryFields.map((field) => (
                  <div key={field.name} className="consult-modal__field">
                    <label htmlFor={`personal-${field.name}`} className="consult-modal__label">
                      {field.label} <span className="consult-modal__optional">{optional}</span>
                    </label>
                    <textarea
                      id={`personal-${field.name}`}
                      className="consult-modal__input consult-modal__textarea"
                      rows={field.rows}
                      maxLength={personalConsultationRules.storyMax}
                      placeholder={field.placeholder}
                      value={form[field.name]}
                      onChange={(event) => update(field.name, event.target.value)}
                    />
                    {field.hint && <p className="consult-modal__hint">{field.hint}</p>}
                    <FieldError message={fieldErrors[field.name]} />
                  </div>
                ))}

                <NoticeBox
                  notice={personalPrivacyNotice}
                  checked={form.privacyAgreed}
                  onChange={(checked) => update('privacyAgreed', checked)}
                />
                <FieldError message={fieldErrors.privacyAgreed} />

                {showHealthNotice && (
                  <NoticeBox
                    notice={healthNotice}
                    className="consult-modal__privacy--health"
                    checked={form.healthAgreed}
                    onChange={(checked) => update('healthAgreed', checked)}
                  />
                )}

                {error && <p className="consult-modal__error" role="alert">{error}</p>}

                <div className="consult-modal__actions">
                  <button type="button" className="consult-modal__prev" onClick={() => setStep(1)}>
                    {personalConsultation.prev}
                  </button>
                  <Button
                    variant="blue"
                    size="lg"
                    type="submit"
                    className="consult-modal__submit"
                    disabled={!canSubmit(form) || submitting}
                  >
                    {submitting ? personalConsultation.submitting : personalConsultation.submit}
                  </Button>
                </div>
              </form>
            )}
          </>
        )}
      </div>
    </div>
  )
}

export default PersonalConsultationModal

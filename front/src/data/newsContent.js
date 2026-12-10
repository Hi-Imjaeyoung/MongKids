// 수업 현장(SCR-006) 화면 문구

// 연구소 히어로와 같은 형태 (2026-12-10): 영문 소제목은 홈 수업 현장 섹션과 같은 CLASSROOM STORIES
export const newsHero = {
  eyebrow: 'CLASSROOM STORIES',
  title: '아이들이 신나게 뛰노는 현장',
  description: '몽키즈의 수업과 행사 현장, 새로운 소식을 사진과 함께 만나보세요.',
}

// id는 백엔드 PostCategory 값. ALL은 분류 없이 전체 조회
// 현장 사진(EVENT) 분류는 삭제했다 (2026-11-05, 기존 게시물은 백엔드에서 게시글로 옮김 FR-008)
export const newsCategories = [
  { id: 'ALL', label: '전체' },
  { id: 'GENERAL', label: '게시글', tone: 'yellow' },
  { id: 'NEWS', label: '소식', tone: 'blue' },
]

export const newsList = {
  totalPrefix: '총',
  totalSuffix: '건',
  write: '글쓰기',
  loadMore: '더 보기',
  empty: '아직 등록된 게시물이 없어요.',
  loading: '게시물을 불러오는 중이에요.',
  imageLabel: '대표 사진',
}

export const newsDetail = {
  backToList: '목록으로',
  edit: '수정',
  delete: '삭제',
  deleteConfirm: '이 게시물을 삭제할까요?',
  loading: '게시물을 불러오는 중이에요.',
  notFound: '게시물을 찾을 수 없어요.',
  photoAlt: (index, total) => `현장 사진 ${index}/${total}`,
  photoOpen: (index, total) => `현장 사진 ${index}/${total} 크게 보기`,
  // 사진만 게시물 카드뉴스 (2026-11-05)
  cardNews: '현장 사진 넘겨 보기',
  cardPrev: '이전 사진',
  cardNext: '다음 사진',
  cardGoTo: (index) => `${index}번째 사진 보기`,
  // 하단 썸네일 슬라이드: 같은 분류에서 지금 글을 가운데에 둔 3개, 앞뒤 최대 5개씩 넘겨 봄 (2026-12-10). 수업 현장·연구소 공용
  neighborHeading: '이전·다음 글',
  neighborTags: { newer: '이전 글', current: '지금 보는 글', older: '다음 글' },
  // < > 는 페이지 이동 없이 썸네일 줄만 1칸씩 넘긴다
  neighborSlidePrev: '이전 글 더 보기',
  neighborSlideNext: '다음 글 더 보기',
  neighborLogin: '로그인하면 더 많은 글을 볼 수 있어요.',
}

// 게시물 공감 (FR-011). 수업 현장·몽키즈 연구소 상세에서 함께 쓴다
export const newsLike = {
  label: '공감',
  loginRequired: '로그인하면 공감할 수 있어요.',
}

// 게시물 댓글 (FR-010). 수업 현장 게시물에만 있다
export const newsComments = {
  title: '댓글',
  placeholder: '따뜻한 댓글을 남겨 주세요 (1,000자 이내)',
  maxLength: 1000,
  submit: '등록',
  submitting: '등록 중…',
  delete: '삭제',
  deleteConfirm: '이 댓글을 삭제할까요?',
  mineBadge: '내가 쓴 댓글',
  loadMore: '댓글 더 보기',
  empty: '아직 댓글이 없어요. 첫 댓글을 남겨 주세요.',
  loading: '댓글을 불러오는 중이에요.',
  loginRequired: '로그인하면 댓글을 남길 수 있어요.',
  login: '로그인',
  errors: {
    required: '댓글 내용을 입력해 주세요.',
    submit: '댓글을 등록하지 못했어요. 잠시 후 다시 시도해 주세요.',
  },
}

export const newsEditor = {
  createTitle: '게시물 작성',
  editTitle: '게시물 수정',
  category: '분류',
  title: '제목',
  titlePlaceholder: '제목을 입력해 주세요 (100자 이내)',
  // 형식: 글과 사진(본문 편집기) / 사진만(상세에서 카드뉴스로 넘겨 봄). 수업 현장만 고를 수 있다
  format: '형식',
  formats: [
    { id: 'text', label: '글과 사진' },
    { id: 'photos', label: '사진만' },
  ],
  photosLabel: '사진',
  photosHint: '글 없이 사진만 올려요. 상세 화면에서 카드뉴스처럼 넘겨 볼 수 있어요. 최대 10장, 장당 10MB 이하 (JPG·PNG·WEBP). 첫 사진이 대표 사진이에요.',
  photoUploader: {
    add: '사진 추가',
    remove: (index) => `${index}번 사진 빼기`,
    moveBefore: (index) => `${index}번 사진 앞으로`,
    moveAfter: (index) => `${index}번 사진 뒤로`,
    countError: '사진만 형식은 최대 10장까지 올릴 수 있어요.',
    fileError: 'JPG·PNG·WEBP 형식의 10MB 이하 사진만 올릴 수 있어요.',
  },
  content: '본문',
  contentHint: '사진은 본문 원하는 위치에 1~3장씩 나란히 넣을 수 있어요. 게시물당 최대 20장, 장당 10MB 이하 (JPG·PNG·WEBP). 처음 나오는 사진이 대표 사진이에요.',
  toolbar: {
    label: '본문 서식',
    bold: '굵게',
    italic: '기울임',
    underline: '밑줄',
    link: '링크',
    linkPrompt: '연결할 주소를 입력해 주세요 (http:// 또는 https://). 비우면 링크를 지워요.',
    bulletList: '글머리 목록',
    orderedList: '번호 목록',
    blockquote: '인용',
    horizontalRule: '구분선',
    photos: '사진',
  },
  photoGroup: {
    add: '사진 추가',
    captionPlaceholder: '사진 설명 (선택, 200자 이내)',
    moveBefore: '앞으로',
    moveAfter: '뒤로',
    removePhoto: '사진 빼기',
    removeGroup: '사진 묶음 삭제',
    uploading: '사진을 올리는 중이에요…',
  },
  cancel: '취소',
  submitCreate: '등록하기',
  submitEdit: '수정하기',
  submitting: '저장 중…',
  loginRequired: '게시물은 로그인한 뒤 작성할 수 있어요.',
  login: '로그인',
  staffOnly: '게시물은 직원만 작성할 수 있어요.',
  forbidden: '작성자나 관리자만 게시물을 수정할 수 있어요.',
  loading: '불러오는 중이에요.',
  errors: {
    required: '제목과 본문을 입력해 주세요.',
    photosRequired: '제목을 입력하고 사진을 1장 이상 올려 주세요.',
    tooMany: '사진은 게시물당 최대 20장까지 올릴 수 있어요.',
    tooManyInGroup: '사진은 한 묶음에 최대 3장까지 넣을 수 있어요.',
    invalidFile: 'JPG·PNG·WEBP 형식의 10MB 이하 사진만 올릴 수 있어요.',
    invalidLink: 'http:// 또는 https://로 시작하는 주소만 연결할 수 있어요.',
    upload: '사진을 올리지 못했어요. 잠시 후 다시 시도해 주세요.',
    uploading: '사진을 다 올린 뒤 저장해 주세요.',
    submit: '저장하지 못했어요. 잠시 후 다시 시도해 주세요.',
  },
}

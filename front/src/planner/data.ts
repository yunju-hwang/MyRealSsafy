export const questions = [
 {title:'누구와 여행을 떠나나요?',hint:'함께하는 사람에 따라 여행의 즐거움도 달라져요.',options:['나 홀로','연인','친구','가족','동료','반려동물','단체 여행','아직 미정','아이와 함께']},
 {title:'여행에서 무엇을 가장 기대하나요?',hint:'가장 기대되는 순간 하나를 골라보세요.',options:['힐링','먹방','모험','인생샷','역사·문화','쇼핑','자연 탐방','액티비티','랜드마크 수집']},
 {title:'여행할 때 나의 소비 스타일은?',hint:'여행지에서 지갑을 여는 나만의 기준은 무엇인가요?',options:['지갑을 지키는 짠돌이','합리적인 가성비 헌터','쓸 때는 쓰는 선택적 소비러','오늘만 사는 부르주아','맛집에 집중','좋은 숙소가 먼저','체험에는 아낌없이','할인부터 챙기기','총예산 미리 정하기'],notes:['아낀 만큼 더 멀리','가격과 만족도의 균형','좋아하는 것에는 아낌없이','오늘의 경험은 오늘만','한 끼는 제대로','편안한 잠이 중요해요','추억이 될 활동에 투자','쿠폰과 특가를 찾아요','정한 금액 안에서 자유롭게']},
 {title:'어떤 속도로 여행하는 것을 좋아하나요?',hint:'나에게 편안한 여행의 속도를 찾아보세요.',options:['느긋하게 쉬어가기','여유와 관광 반반','알차게 돌아보기','하루를 빈틈없이 채우기','한곳에 오래 머물기','오후부터 천천히','아침부터 부지런히','하루씩 속도 바꾸기','날마다 기분대로']},
 {title:'어떤 장소에 마음이 끌리나요?',hint:'사진 속으로 들어갈 수 있다면 어디로 가고 싶나요?',options:['바다','산·숲','도시 야경·전망대','시골 마을·숨은 명소','감성 카페·온천','역사 유적지·박물관','전통시장','테마파크·축제','유명 관광지·랜드마크']},
 {title:'나의 여행 계획 스타일은?',hint:'출발 전에 얼마나 자세하게 준비하나요?',options:['시간 단위로 계획하는 완벽한 계획형','주요 장소만 정하는 적당한 계획형','발길 닿는 대로 움직이는 즉흥형','지도에 후보 모으기','숙소와 교통만 예약','동행인과 나눠서 준비','날씨별 대안 준비','동선부터 맞추기','현지에서 추천받기']},
 {title:'여행에서 선호하는 음식은?',hint:'여행 중 가장 먼저 찾아볼 메뉴를 골라보세요.',options:['현지인 추천 맛집','유명 맛집','길거리 음식','전통 음식','감성 카페와 디저트','고급 레스토랑','가성비 좋은 식당','음식은 크게 중요하지 않음','제철 재료 요리']},
 {title:'여행에서 절대 포기할 수 없는 것은?',hint:'여행에서 가장 중요하게 생각하는 것 하나를 골라보세요.',options:['음식','숙소','관광','체험','휴식','사진','비용 절약','편한 이동','함께하는 시간']},
]
export function normalizeAnswers(answers: Answers): Answers {
 const aliases: Record<string, string> = {
  산:'산·숲', 숲:'산·숲', '도시 야경':'도시 야경·전망대', 전망대:'도시 야경·전망대',
  '시골 마을':'시골 마을·숨은 명소', '숨은 명소':'시골 마을·숨은 명소',
  '감성 카페':'감성 카페·온천', '온천·스파':'감성 카페·온천',
  '역사 유적지':'역사 유적지·박물관', '전시·박물관':'역사 유적지·박물관',
  테마파크:'테마파크·축제', 축제:'테마파크·축제',
  '유명 관광지':'유명 관광지·랜드마크', 랜드마크:'유명 관광지·랜드마크',
 }
 return answers[4] ? {...answers, 4:[...new Set(answers[4].map(place=>aliases[place]??place))]} : answers
}
export const regions=['서울','부산','대구','인천','광주','대전','울산','세종','경기','강원','충북','충남','전북','전남','경북','경남','제주']
export const mapPositions=[[100,55],[170,192],[141,147],[73,60],[81,172],[104,120],[176,163],[92,101],[105,76],[151,43],[131,97],[70,119],[91,148],[70,198],[161,119],[131,177],[83,226]]
export const requests=['여유로운 일정','맛집 위주','이동 최소화','비 오는 날 대비','유명 관광지 필수','숨은 명소 탐방','랜드마크 수집','숙소 주변 중심','사진 명소 중심','야간 관광','반려동물 동반','아이와 함께하기']
export type Answers=Record<number,string[]>
export type KtxStation = 'SEOUL' | 'BUSAN'
export type KtxMode = 'ARRIVE_BY' | 'DEPART_AFTER'
export type KtxOptions = {
  enabled: boolean
  origin: KtxStation
  destination: KtxStation
  date: string
  time: string
  mode: KtxMode
  recommendedArrivalDate: string
}
export type Conditions={region:string,days:number,start:string,end:string,startTime:string,endTime:string,dateMode:'미정'|'기간 기준'|'직접 선택',companion:string,people:number,budget:number|null,transport:string,tags:string[],notes:string,ktx?:KtxOptions}
export type Stop={id:string,name:string,description:string,kind:string,minutes:number,cost:number,x:number,y:number,realIndex?:number}
export type Day={stops:Stop[],rain:boolean}
export type PlannerTrip={title:string,stops:string[],days:number,itinerary:Day[],conditions:Conditions}
export const initConditions=(answers:Answers):Conditions=>({region:'',days:1,start:'',end:'',startTime:'09:00',endTime:'18:00',dateMode:'직접 선택',companion:answers[0]?.[0]||'아직 미정',people:answers[0]?.[0]==='나 홀로'?1:2,budget:300000,transport:'대중교통',tags:[],notes:'',ktx:{enabled:false,origin:'SEOUL',destination:'BUSAN',date:'',time:'11:00',mode:'ARRIVE_BY',recommendedArrivalDate:''}})
export function analyze(answers:Answers){
 const a=normalizeAnswers(answers)
 const have=(q:number,...values:string[])=>values.filter(v=>a[q]?.includes(v)).length
 const priorities=(a[7]||[]).slice(0,3)
 const top=priorities[0]
 const weight=(name:string)=>[1,.65,.35][priorities.indexOf(name)]??0
 const spend=a[2]?.[0], planning=a[5]?.[0]
 const planningBonus=[65,35,0,25,15,30,55,50,5][questions[5].options.indexOf(planning??'')]??0
 const savingBonus=[60,40,12,0,0,0,0,50,35][questions[2].options.indexOf(spend??'')]??0
 const scores=[
  25+32*have(1,'힐링')+15*have(4,'산·숲','감성 카페·온천','바다')+18*weight('휴식')+14*weight('숙소')+12*have(3,'느긋하게 쉬어가기','한곳에 오래 머물기','오후부터 천천히')+18*have(2,'좋은 숙소가 먼저')+8*weight('함께하는 시간'),
  24+38*have(1,'먹방')+16*Number(!!a[6]?.length&&!have(6,'음식은 크게 중요하지 않음'))+20*weight('음식')+24*have(2,'맛집에 집중'),
  22+27*have(1,'모험','액티비티')+15*have(4,'산·숲','테마파크·축제')+18*weight('체험')+10*weight('관광')+8*weight('사진')+24*have(2,'체험에는 아낌없이'),
  25+planningBonus+10*have(3,'하루를 빈틈없이 채우기','아침부터 부지런히')+8*weight('관광')+8*weight('편한 이동'),
  22+savingBonus+18*weight('비용 절약'),
 ]
 const types=['여유로운 낭만 수집가','위장이 이끄는 여행가','호기심 가득한 모험가','분 단위 여행 설계자','지갑 지킴이 탐험대']
 const dominant=scores.indexOf(Math.max(...scores))
 const name=have(1,'랜드마크 수집')?'전국 도감 정복자':have(1,'인생샷')||top==='사진'?'셔터를 멈출 수 없는 여행가':spend===questions[2].options[3]?'오늘만 사는 부르주아':planning===questions[5].options[2]&&dominant!==1?'발길 닿는 대로 방랑자':types[dominant]
 return {name,priorities,scores:scores.map(v=>Math.min(100,Math.round(v))),dominant,description:['멋진 풍경 앞에서는 알람도 잠시 꺼두는 편이에요.','다음 명소보다 다음 한 입이 더 기대되는 여행자예요.','처음 보는 길이라면 오히려 한 걸음 더 가보고 싶어져요.','잘 맞아떨어지는 일정표도 여행의 즐거움 중 하나예요.','현명하게 아낀 예산만큼 다음 여행이 가까워져요.'][dominant],style:['한 장소에 오래 머무는 느린 여행','시장과 골목을 따라가는 미식 여행','자연과 체험을 엮는 탐험 여행','동선을 정리해 빈틈없이 즐기는 여행','부담 없이 알차게 즐기는 실속 여행'][dominant],tags:[...new Set([...priorities.filter(Boolean),...(a[1]||[]),...(a[4]||[])])].slice(0,7),recommended:have(4,'바다')?['부산','제주','강원']:have(4,'산·숲')?['강원','제주','경기']:dominant===1?['전북','부산','서울']:['제주','서울','부산']}
}
export function dateKey(d:Date){return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`}
export function plusDays(key:string,amount:number){const d=new Date(`${key}T12:00:00`);d.setDate(d.getDate()+amount);return dateKey(d)}
export function poolFor(region:string,places:string[][]):Stop[]{
 const scene:Stop[]= [['도심 산책 코스','관광'],['로컬 시장','미식'],['전망 산책길','사진'],['문화 전시관','실내'],['동네 카페 거리','휴식'],['자연 탐방로','체험'],['저녁 야경 코스','사진'],['공예 체험관','실내']].map(([name,kind],i)=>({id:`${region}-${i}`,name:`${region} ${name}`,description:'지역 특성을 반영해 구성한 시연용 코스입니다.',kind,minutes:[45,70,50,90,60,100,50,80][i],cost:[0,22000,0,12000,14000,18000,0,16000][i],x:[26,44,71,56,35,78,59,22][i],y:[62,37,26,70,23,57,44,42][i]}))
 const lookup=region==='전북'?'전주':region
 const real=places.flatMap(([name,r,t,description],i)=>r===lookup?[{id:`place-${i}`,name,description,kind:t,minutes:80,cost:6000,x:47,y:47,realIndex:i}]:[])
 return [...real,...scene]
}
export function makeDays(pool:Stop[],c:Conditions,profile:ReturnType<typeof analyze>,variant:number,pace:string|undefined):Day[]{
 const preferred=['휴식','미식','체험','관광','관광'][profile.dominant]
 const has=(tag:string)=>c.tags.includes(tag)
 const score=(s:Stop)=>Number(s.kind===preferred)*4+Number(has('맛집 위주')&&s.kind==='미식')*6+Number(has('사진 명소 중심')&&s.kind==='사진')*5+Number((has('랜드마크 수집')||has('유명 관광지 필수'))&&s.realIndex!==undefined)*8+Number(has('비 오는 날 대비')&&s.kind==='실내')*5+Number(has('야간 관광')&&s.name.includes('야경'))*5+Number(has('숨은 명소 탐방')&&s.kind==='체험')*5+Number((has('반려동물 동반')||c.companion==='반려동물')&&['관광','사진','체험'].includes(s.kind))*4+Number(has('아이와 함께하기')&&s.kind==='실내')*4+Number(s.realIndex!==undefined)*3-Number(has('이동 최소화')||has('숙소 주변 중심'))*Math.hypot(s.x-47,s.y-47)/8-Number(c.budget!==null&&c.budget/c.people/c.days<45000)*s.cost/10000
 const preference=(s:Stop)=>profile.priorities.reduce((sum,priority,i)=>{
  const weights:Record<string,number>={음식:s.kind==='미식'?6:0,숙소:Math.max(0,5-Math.hypot(s.x-47,s.y-47)/8),관광:s.realIndex!==undefined||s.kind==='관광'?6:0,체험:s.kind==='체험'?6:0,휴식:s.kind==='휴식'?6:0,사진:s.kind==='사진'?6:0,'비용 절약':Math.max(0,5-s.cost/4000)}
  return sum+(weights[priority]||0)*[1,.65,.35][i]
 },0)
 const sorted=[...pool].sort((a,b)=>score(b)+preference(b)-score(a)-preference(a))
 const counts=c.tags.includes('여유로운 일정')?[2]:pace==='하루씩 속도 바꾸기'?[2,4]:pace==='날마다 기분대로'?[3,2,4]:[[2],[3],[3],[4],[2],[2],[4]][questions[3].options.indexOf(pace??'')]??[3]
 let stopIndex=variant
 return Array.from({length:c.days},(_,i)=>({rain:false,stops:Array.from({length:counts[i%counts.length]},()=>sorted[stopIndex++%sorted.length])}))
}

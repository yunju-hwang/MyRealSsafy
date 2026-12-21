const KAKAO_KEY = (import.meta.env.VITE_KAKAO_MAP_APP_KEY || '').trim()

let loaderPromise = null

export function hasKakaoKey() {
  return Boolean(KAKAO_KEY) && import.meta.env.MODE !== 'test'
}

/**
 * Dynamically loads the Kakao Maps JavaScript SDK (with services library for reverse geocoding).
 * Returns a cached Promise resolving to `window.kakao.maps`.
 */
export function loadKakaoMaps() {
  if (!hasKakaoKey()) {
    return Promise.reject(new Error('KAKAO_KEY_MISSING'))
  }
  if (typeof window === 'undefined' || typeof document === 'undefined') {
    return Promise.reject(new Error('NO_WINDOW'))
  }
  if (window.kakao?.maps?.Map) {
    return Promise.resolve(window.kakao.maps)
  }
  if (loaderPromise) return loaderPromise

  loaderPromise = new Promise((resolve, reject) => {
    const onReady = () => {
      if (!window.kakao?.maps?.load) {
        loaderPromise = null
        reject(new Error('카카오 지도 SDK를 초기화하지 못했습니다.'))
        return
      }
      window.kakao.maps.load(() => {
        if (window.kakao?.maps?.Map) {
          resolve(window.kakao.maps)
        } else {
          loaderPromise = null
          reject(new Error('카카오 지도 객체를 불러오지 못했습니다.'))
        }
      })
    }

    const existing = document.querySelector('script[data-kakao-maps-sdk="1"]')
    if (existing) {
      if (window.kakao?.maps) onReady()
      else {
        existing.addEventListener('load', onReady, { once: true })
        existing.addEventListener('error', () => {
          loaderPromise = null
          reject(new Error('카카오 지도 스크립트를 불러오지 못했습니다.'))
        }, { once: true })
      }
      return
    }

    const script = document.createElement('script')
    script.src = `https://dapi.kakao.com/v2/maps/sdk.js?appkey=${encodeURIComponent(KAKAO_KEY)}&autoload=false&libraries=services`
    script.async = true
    script.dataset.kakaoMapsSdk = '1'
    script.onload = onReady
    script.onerror = () => {
      loaderPromise = null
      reject(new Error('카카오 지도 스크립트를 불러오지 못했습니다. 키 또는 도메인 설정을 확인해 주세요.'))
    }
    document.head.appendChild(script)
  })

  return loaderPromise
}

const commons = 'https://commons.wikimedia.org/wiki/File:'
const licenses = 'https://creativecommons.org/'
export const placePhotos = {
  seongsan: {
    file: 'Seongsan_Ilchulbong_from_the_air.jpg',
    author: 'Korea.net / Korean Culture and Information Service',
    license: 'CC BY-SA 2.0',
    terms: 'licenses/by-sa/2.0/',
  },
  gyeongbokgung: {
    file: 'Gyeongbokgung_-_Gwanghwamun_Gate.jpg',
    author: 'Yuliya Boda',
    license: 'CC BY-SA 4.0',
    terms: 'licenses/by-sa/4.0/',
  },
  haeundae: {
    file: 'Haeundae_Beach_on_a_Sunny_Day.jpg',
    author: 'Hajo Schatz',
    license: 'CC BY-SA 2.0',
    terms: 'licenses/by-sa/2.0/',
  },
  hanok: {
    file: 'Jeonju-_Part_I_-_Jeonju3120.jpg',
    author: 'lumoplank',
    license: 'CC0 1.0',
    terms: 'publicdomain/zero/1.0/',
  },
}

export const photoSource = id => commons + placePhotos[id].file
export const photoLicense = id => licenses + placePhotos[id].terms
export const photoUrl = id => import.meta.env.BASE_URL + 'places/' + id + '.jpg'

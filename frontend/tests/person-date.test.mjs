import assert from 'node:assert/strict'
import test from 'node:test'
import { parseDate, splitDate } from '../src/utils/personDate.ts'

test('birth and death fields round-trip stored dates, including historical years', () => {
  for (const iso of ['0001-01-02', '1896-02-29', '2000-02-29', '-0012-04-30', '+10000-12-31']) {
    assert.equal(parseDate(splitDate(iso)), iso)
  }
  assert.equal(parseDate({ day: '1', month: '2', year: '1940' }), '1940-02-01')
  assert.equal(parseDate(splitDate()), undefined)
})

test('partially entered and impossible dates cannot be submitted', () => {
  for (const [day, month, year] of [
    ['', '2', '2000'], ['1', '', ''], ['29', '2', '1900'], ['31', '4', '2000'],
    ['0', '1', '1940'], ['1', '13', '1940'], ['10', '1', '0'], ['a', '1', '1940'],
  ]) {
    assert.equal(parseDate({ day, month, year }), null)
  }
})

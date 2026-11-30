// Parser for the "typing" input mode (HOM-35). Returns { timeMs, penalty } or throws an Error with a message
// that can be shown under the input.
//
// Accepted:
//   12.34 / 12.345      seconds with up to 3 decimals                    -> 12340 / 12345
//   1:02.45             minutes:seconds(.decimals)                     -> 62450
//   1234                digits only, csTimer style: last two digits are
//                       hundredths, the ones before are seconds, and
//                       anything above 59 seconds carries into minutes -> 12340; 12345 -> 1:23.45
//   12.34+              a +2 on that time
//   DNF, DNF(12.34)     a DNF, optionally with the time it had

export const MAX_TIME_MS = 86_400_000

export function parseManualTime(input) {
  const text = String(input ?? '').trim().toUpperCase()
  if (!text) throw new Error('Type a time, for example 12.34')
  const dnf = text.match(/^DNF(?:\((.*)\))?$/)
  if (dnf) {
    // Without a time the API still needs one; 1 ms means "unknown" and shows as just "DNF".
    return { timeMs: dnf[1] ? parsePlain(dnf[1].trim()) : 1, penalty: 'DNF' }
  }
  if (text.endsWith('+')) return { timeMs: parsePlain(text.slice(0, -1).trim()), penalty: 'PLUS_TWO' }
  return { timeMs: parsePlain(text), penalty: 'NONE' }
}

function parsePlain(text) {
  let ms
  let match
  if ((match = text.match(/^(\d+):([0-5]?\d)(?:\.(\d{1,3}))?$/))) {
    ms = Number(match[1]) * 60000 + Number(match[2]) * 1000 + fractionMs(match[3])
  } else if ((match = text.match(/^(\d+)\.(\d{0,3})$/))) {
    ms = Number(match[1]) * 1000 + fractionMs(match[2])
  } else if ((match = text.match(/^\d{1,8}$/))) {
    const digits = text.padStart(3, '0')
    const hundredths = Number(digits.slice(-2))
    const rest = Number(digits.slice(0, -2)) // seconds, or minutes and seconds when there are more than 4 digits
    const seconds = digits.length > 4 ? rest % 100 : rest
    const minutes = digits.length > 4 ? Math.floor(rest / 100) : 0
    ms = minutes * 60000 + seconds * 1000 + hundredths * 10
  } else {
    throw new Error('Use a format like 12.34, 1:02.45, 1234 or DNF')
  }
  if (ms < 1) throw new Error('The time must be more than 0')
  if (ms > MAX_TIME_MS) throw new Error('The time must be under 24 hours')
  return ms
}

function fractionMs(fraction) {
  if (!fraction) return 0
  return Number(fraction.padEnd(3, '0'))
}

// Scramble preview (HOM-21): turns the API's 54-character facelet string into cells of a 2D cube net.
// Faces in the string: U R F D L B, nine stickers each, row by row. Net layout (cross):
//        U
//     L  F  R  B
//        D

export const FACE_ORDER = ['U', 'R', 'F', 'D', 'L', 'B']

export const FACE_COLORS = {
  U: '#ffffff', // white
  R: '#e8112d', // red
  F: '#00a651', // green
  D: '#ffd500', // yellow
  L: '#ff8200', // orange
  B: '#0051ba', // blue
}

/** Top-left corner of each face in the net, in sticker units (the net is 12 wide and 9 high). */
const FACE_OFFSET = { U: [3, 0], L: [0, 3], F: [3, 3], R: [6, 3], B: [9, 3], D: [3, 6] }

/**
 * @returns 54 cells { x, y, face, color } with x and y in sticker units. Throws for a string that is not
 * 54 characters of U R F D L B.
 */
export function faceletsToCells(facelets) {
  if (typeof facelets !== 'string' || !/^[URFDLB]{54}$/.test(facelets)) {
    throw new Error('facelets must be 54 characters of U, R, F, D, L and B')
  }
  const cells = []
  FACE_ORDER.forEach((face, faceIndex) => {
    const [ox, oy] = FACE_OFFSET[face]
    for (let i = 0; i < 9; i++) {
      const sticker = facelets[faceIndex * 9 + i]
      cells.push({ x: ox + (i % 3), y: oy + Math.floor(i / 3), face, color: FACE_COLORS[sticker] })
    }
  })
  return cells
}

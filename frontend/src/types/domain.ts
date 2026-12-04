export type Gender = 'MALE' | 'FEMALE'

export interface Person {
  id: string
  firstName: string
  lastName: string
  middleName?: string
  maidenName?: string
  gender: Gender | null
  birthDate?: string // ISO YYYY-MM-DD
  birthDateApprox?: boolean
  deathDate?: string
  deathDateApprox?: boolean
  birthPlace?: string
  deathPlace?: string
  notes?: string
}

export type PersonInput = Omit<Person, 'id' | 'gender'> & { gender: Gender }

export interface TreeNode {
  id: string
  firstName: string
  lastName: string
  middleName?: string
  gender: Gender | null
  birthDate?: string
  deathDate?: string
  primaryPhotoId?: string | null
}

export interface Photo {
  id: string
  primary: boolean
  contentType: string
}

export type RelationshipType = 'PARENT_CHILD' | 'SPOUSE' | 'SIBLING'
export type SpouseStatus = 'MARRIED' | 'DIVORCED' | 'WIDOWED' | 'PARTNERSHIP'

export interface Relationship {
  id: string
  type: RelationshipType
  personAId: string
  personBId: string
  marriageDate?: string
  divorceDate?: string
  status?: SpouseStatus
}

export interface Relatives {
  parents: Person[]
  children: Person[]
  spouses: Person[]
  siblings: Person[]
}

export interface TreeGraph {
  nodes: TreeNode[]
  edges: Relationship[]
}

import type { TreeGraph } from '../types/domain'
import { treeRequest } from './http'

export function getTree(): Promise<TreeGraph> {
  return treeRequest<TreeGraph>('/graph')
}

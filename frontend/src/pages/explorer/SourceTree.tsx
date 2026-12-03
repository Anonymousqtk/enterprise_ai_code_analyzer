import { useState } from 'react'
import type { IndexedFile } from '../../features/explorer/api/explorer'

type Props={files:IndexedFile[];selected:string;onSelect:(path:string)=>void}
type Folder={name:string;path:string;files:IndexedFile[];children:Folder[]}

function tree(files:IndexedFile[]):Folder{
  const root:Folder={name:'Source',path:'',files:[],children:[]}
  for(const file of files){
    const parts=file.path.split('/')
    let parent=root
    for(const name of parts.slice(0,-1)){
      let folder=parent.children.find(child=>child.name===name)
      if(!folder){
        folder={name,path:parent.path+name+'/',files:[],children:[]}
        parent.children.push(folder)
      }
      parent=folder
    }
    parent.files.push(file)
  }
  return root
}

function Branch({node,selected,onSelect}:{
  node:Folder;selected:string;onSelect:(path:string)=>void
}){
  const [open,setOpen]=useState(true)
  return <li className="source-folder">
    <button type="button" aria-expanded={open} onClick={()=>setOpen(value=>!value)}>
      <span aria-hidden="true">{open?'▾':'▸'}</span> 📁 {node.name}
    </button>
    {open&&<ul>
      {node.children.map(child=><Branch key={child.path} node={child}
        selected={selected} onSelect={onSelect}/>)}
      {node.files.map(file=><li key={file.path}>
        <button type="button" className={selected===file.path?'selected':''}
          aria-pressed={selected===file.path} onClick={()=>onSelect(file.path)}>
          <span aria-hidden="true">📄</span> {file.path.split('/').at(-1)}
        </button>
      </li>)}
    </ul>}
  </li>
}
export function SourceTree({files,selected,onSelect}:Props){
  const root=tree(files)
  return <ul className="source-tree" aria-label="Cây thư mục mã nguồn">
    {root.children.map(node=><Branch key={node.path} node={node}
      selected={selected} onSelect={onSelect}/>)}
    {root.files.map(file=><li key={file.path}>
      <button className={selected===file.path?'selected':''} type="button"
        onClick={()=>onSelect(file.path)}>📄 {file.path}</button>
    </li>)}
  </ul>
}

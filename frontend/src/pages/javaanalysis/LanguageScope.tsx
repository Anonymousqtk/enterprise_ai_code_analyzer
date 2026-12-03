import type { SourceIndex } from '../../features/explorer/api/explorer'
type Props={index:SourceIndex|null;loading:boolean}
export function LanguageScope({index,loading}:Props){
  const languages=(index?.languages??[]).filter(lang=>lang.files>0)
  const total=index?.fileCount??0
  return <section id="p10-languages" className="panel p10-languages" aria-labelledby="p10-language-title">
    <div className="p10-section-head"><div>
      <span className="micro-label">PHẠM VI MÃ NGUỒN / P07</span>
      <h2 id="p10-language-title">Dự án sử dụng những ngôn ngữ nào?</h2>
      <p>Tổng hợp từ chỉ mục file thật, giúp nhận biết phần nào đã có analyzer và phần nào cần triển khai tiếp.</p>
    </div>{index&&<span className="p10-count">{total} file được lập chỉ mục</span>}</div>
    {loading?<div className="p10-empty">Đang kiểm tra các ngôn ngữ trong snapshot…</div>:
      !index?<div className="p10-empty">Chọn snapshot đã lập chỉ mục tại Source Explorer để xem thành phần mã nguồn.</div>:
      <div className="p10-language-list">
        {languages.map(lang=>{
          const java=lang.language==='Java'
          const percent=total>0?100*lang.files/total:0
          return <div className="p10-language-row" key={lang.language}>
            <div className="p10-language-text">
              <strong>{lang.language}</strong><span>{lang.files} file · {lang.lines} dòng</span>
              <small>{java?'P10: phân tích Java có AST (vẫn giới hạn)':'Ngoài phạm vi phân tích P10'}</small>
            </div>
            <div className="p10-language-track" role="meter" aria-label={lang.language}
              aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(percent)}>
              <span className={java?'p10-language-bar p10-language-bar--java':'p10-language-bar'}
                style={{width:percent+'%'}}/>
            </div>
            <strong className="p10-language-percent">{Math.round(percent)}%</strong>
          </div>
        })}
        <p className="p10-language-footnote">
          Tỷ lệ phản ánh số file theo ngôn ngữ, <strong>không phải phần trăm chất lượng hoặc độ an toàn</strong>.
          Chỉ Java được P10 kiểm tra bằng ba heuristic hiện có.
          <a href="#explorer"> Xem cây thư mục P07 →</a>
        </p>
      </div>}
  </section>
}

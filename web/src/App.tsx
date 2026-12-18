import { useRef, useState } from "react";
import { Archive, ArrowDownToLine, FileArchive, FileUp, FolderArchive, LockKeyhole, ShieldCheck, Trash2 } from "lucide-react";
import { BlobReader, BlobWriter, ZipReader, ZipWriter } from "@zip.js/zip.js";

export default function App() {
  const [mode, setMode] = useState<"compress" | "extract">("compress");
  const [files, setFiles] = useState<File[]>([]);
  const [password, setPassword] = useState("");
  const [level, setLevel] = useState("6");
  const [busy, setBusy] = useState(false);
  const [status, setStatus] = useState("Tus archivos se procesan localmente en este navegador.");
  const picker = useRef<HTMLInputElement>(null);

  async function compress() {
    if (!files.length) return;
    setBusy(true);
    try {
      const writer = new ZipWriter(new BlobWriter("application/zip"));
      for (const file of files) {
        await writer.add(file.name, new BlobReader(file), {
          level: Number(level),
          password: password || undefined,
          encryptionStrength: password ? 3 : undefined
        });
      }
      const blob = await writer.close();
      save(blob, "solrac-archive.zip");
      setStatus(`ZIP creado · ${size(blob.size)}. Descarga iniciada.`);
    } catch (e) { setStatus(`Error al comprimir: ${message(e)}`); }
    finally { setBusy(false); }
  }

  async function extract(file: File) {
    setBusy(true);
    try {
      const reader = new ZipReader(new BlobReader(file), { password: password || undefined });
      const entries = await reader.getEntries();
      let count = 0;
      for (const entry of entries) {
        if (entry.directory || !entry.getData) continue;
        const blob = await entry.getData(new BlobWriter(), { password: password || undefined });
        const safeName = entry.filename.split("/").filter(Boolean).pop() || "archivo-extraido";
        save(blob, safeName);
        count++;
      }
      await reader.close();
      setStatus(`Extracción terminada: ${count} archivo(s). El navegador descargó cada archivo por separado.`);
    } catch (e) { setStatus(`Error al extraer: ${message(e)}. Comprueba la contraseña y el formato.`); }
    finally { setBusy(false); }
  }

  function save(blob: Blob, filename: string) {
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement("a");
    anchor.href = url; anchor.download = filename; anchor.click();
    window.setTimeout(() => URL.revokeObjectURL(url), 1500);
  }

  return <main className="shell">
    <header className="topbar"><a className="brand" href="#"><span className="brand-icon"><Archive size={21}/></span>Solrac <b>ZIP</b></a><span className="local"><ShieldCheck size={15}/> Procesamiento local</span></header>
    <section className="hero"><div className="eyebrow">ADMINISTRADOR DE ARCHIVOS · FASE 1</div><h1>Todo en orden.<br/><em>Todo comprimido.</em></h1><p>Comprime y extrae archivos ZIP de forma sencilla y privada, directamente desde tu navegador.</p></section>
    <section className="workspace">
      <div className="tabs"><button className={mode==="compress"?"active":""} onClick={()=>setMode("compress")}><FolderArchive size={17}/> Comprimir</button><button className={mode==="extract"?"active":""} onClick={()=>setMode("extract")}><FileArchive size={17}/> Extraer ZIP</button></div>
      <div className="panel">
        <div className="panel-heading"><div><h2>{mode==="compress"?"Crear archivo ZIP":"Extraer archivo ZIP"}</h2><p>{mode==="compress"?"Añade archivos para guardarlos en un solo paquete.":"Selecciona un ZIP para extraer su contenido."}</p></div><span className="step">FASE 01</span></div>
        <input ref={picker} hidden type="file" multiple={mode==="compress"} accept={mode==="extract"?".zip,application/zip":undefined} onChange={e=>{const chosen=Array.from(e.target.files||[]);if(mode==="compress")setFiles(old=>[...old,...chosen]);else if(chosen[0])void extract(chosen[0]);e.currentTarget.value="";}}/>
        <button className="dropzone" disabled={busy} onClick={()=>picker.current?.click()}><span className="upload-icon"><FileUp size={25}/></span><strong>{mode==="compress"?"Seleccionar archivos":"Seleccionar archivo ZIP"}</strong><span>Explora los archivos de tu dispositivo</span><small>El procesamiento ocurre en tu navegador</small></button>
        {mode==="compress"&&<><div className="file-list">{files.map((file,i)=><div className="file-row" key={i}><FileArchive size={18}/><span>{file.name}<small>{size(file.size)}</small></span><button aria-label="Quitar archivo" onClick={()=>setFiles(old=>old.filter((_,n)=>n!==i))}><Trash2 size={16}/></button></div>)}</div>
        <div className="settings"><label>Nivel de compresión<select value={level} onChange={e=>setLevel(e.target.value)}><option value="1">Rápida</option><option value="6">Equilibrada</option><option value="9">Máxima</option></select></label><label><span><LockKeyhole size={15}/> Contraseña opcional</span><input type="password" value={password} onChange={e=>setPassword(e.target.value)} placeholder="Proteger ZIP"/></label></div>
        <button className="primary" disabled={!files.length||busy} onClick={()=>void compress()}>{busy?"Procesando…":"Crear y descargar ZIP"} <ArrowDownToLine size={18}/></button></>}
        {mode==="extract"&&<div className="settings"><label><span><LockKeyhole size={15}/> Contraseña (si aplica)</span><input type="password" value={password} onChange={e=>setPassword(e.target.value)} placeholder="Contraseña del ZIP"/></label></div>}
        <div className="status" role="status">{busy&&<span className="spinner"/>}{status}</div>
      </div>
    </section>
    <footer><span>© {new Date().getFullYear()} Solrac ZIP</span><span><ShieldCheck size={14}/> Los archivos no se suben a nuestros servidores</span></footer>
  </main>;
}
function size(n:number){return n<1024?`${n} B`:n<1048576?`${(n/1024).toFixed(1)} KB`:`${(n/1048576).toFixed(1)} MB`;}
function message(e:unknown){return e instanceof Error?e.message:"error desconocido";}

import { router } from 'expo-router';
import { useEffect, useState } from 'react';

const APK = 'https://expo.dev/artifacts/eas/-hZjFNT_jJluGWwpOfZ4hYDqV72gs8L0Qn9a9-9SvV0.apk';
const GITHUB = 'https://github.com/LearnLite-Cloud-Build/LearnLite';
const MMC = 'https://github.com/Mentor-Me-Collective/google-cloud-launchpad-showcase/pull/3';
const API = 'https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app/docs';

const shots = [
  ['01-login.png', 'Welcome to LearnLite'],
  ['02-student-dashboard.png', 'Personal learning dashboard'],
  ['03-learning-modules.png', 'Explore learning modules'],
  ['04-interactive-activity.png', 'Interactive learning'],
  ['05-lesson-completion.png', 'Learning achievements'],
  ['06-offline-modules.png', 'Offline learning'],
  ['07-teacher-dashboard.png', 'Educator dashboard'],
  ['08-assign-module.png', 'Classroom assignments'],
];

const people = [
  ['EN', 'Elvis Ncube', 'Backend & Cloud Engineering', 'EXMARK-DESIGNS'],
  ['HO', 'Harold Ormeño Meneses', 'Frontend & Mobile Engineering', 'haroldom'],
  ['AL', 'Aashma Lama', 'Project Leadership & Security', 'Aashmalama'],
  ['RT', 'Reshma Thomas', 'AI & Educational Content', 'rshmthomas-cyber'],
  ['EL', 'Ernest Lukheli', 'Quality Assurance', 'elukheli-beep'],
];

function Logo() {
  return (
    <a className="ll-logo" href="#top" aria-label="LearnLite homepage">
      <img src="/brand/logo.svg" alt="" width={40} height={40}/>
      <span>Learn<span className="ll-blue">Lite</span></span>
    </a>
  );
}

function Check({children}: {children: string}) {
  return (
    <div className="ll-check">
      <span aria-hidden="true">✓</span>
      {children}
    </div>
  );
}

function Phone({index, className = ''}: {
  index: number;
  className?: string;
}) {
  return (
    <div className={'ll-phone ' + className}>
      <img
        src={'/brand/' + shots[index][0]}
        alt={shots[index][1]}
        decoding="async"
      />
    </div>
  );
}

export default function PublicLanding() {
  const [menu, setMenu] = useState(false);
  const [selected, setSelected] = useState<number | null>(null);

  useEffect(() => {
    const close = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setSelected(null);
    };
    window.addEventListener('keydown', close);
    return () => window.removeEventListener('keydown', close);
  }, []);

  return (
    <div className="ll-page" id="top">
      <style>{CSS}</style>

      <header className="ll-header">
        <div className="ll-nav ll-wrap">
          <Logo/>

          <nav className={menu ? 'll-links ll-open' : 'll-links'}>
            {[
              ['Platform', '#platform'],
              ['Students', '#students'],
              ['Educators', '#educators'],
              ['Technology', '#technology'],
              ['About', '#about'],
            ].map(([label, href]) => (
              <a key={label} href={href} onClick={() => setMenu(false)}>
                {label}
              </a>
            ))}
          </nav>

          <div className="ll-nav-actions">
            <a className="ll-nav-download" href={APK}>
              ↓ Download App
            </a>
            <button className="ll-login" onClick={() => router.push('/login')}>
              Sign in
            </button>
            <button className="ll-primary ll-nav-cta" onClick={() => router.push('/register')}>
              Get started <span>↗</span>
            </button>
            <button
              className="ll-menu"
              aria-label="Toggle navigation"
              aria-expanded={menu}
              onClick={() => setMenu(!menu)}
            >
              {menu ? '✕' : '☰'}
            </button>
          </div>
        </div>
      </header>

      <main>

        <section className="ll-hero ll-wrap">
          <div className="ll-hero-copy">
            <div className="ll-pill">
              <span className="ll-dot"/>
              OFFLINE-FIRST. AI-ASSISTED. ACCESSIBLE.
            </div>

            <h1>
              Learn anywhere.<br/>
              <span className="ll-gradient-text">Teach everywhere.</span>
            </h1>

            <p className="ll-lead">
              LearnLite empowers students and educators to continue
              learning and teaching in communities with limited
              or unreliable internet connectivity. Download lessons,
              study offline and synchronize progress when connectivity returns.
            </p>

            <div className="ll-actions">
              <button className="ll-primary" onClick={() => router.push('/register')}>
                Start learning <span>→</span>
              </button>
              <a className="ll-secondary ll-download" href={APK}>
                <span aria-hidden="true">↓</span>
                Download Android App
              </a>
            </div>

            <div className="ll-benefits">
              <span>✓ Learn with limited connectivity</span>
              <span>✓ AI-assisted content</span>
              <span>✓ Web & Android</span>
            </div>
          </div>

          <div className="ll-hero-art">
            <div className="ll-orbit ll-orbit-one"/>
            <div className="ll-orbit ll-orbit-two"/>

            <div className="ll-hero-label">
              <span className="ll-dot"/> EDUCATION BEYOND CONNECTIVITY
            </div>

            <Phone index={1} className="ll-phone-main"/>
            <Phone index={3} className="ll-phone-back"/>

            <div className="ll-float-card">
              <div className="ll-float-icon">✓</div>
              <div>
                <strong>Keep learning offline.</strong>
                <small>Reconnect. Synchronize. Progress.</small>
              </div>
            </div>

            <div className="ll-art-caption">
              Actual LearnLite interface
            </div>
          </div>
        </section>

        <section className="ll-trust">
          <div className="ll-wrap">
            <p>BUILT WITH WORLD-CLASS CLOUD & AI TECHNOLOGY</p>
            <div className="ll-partners">
              <strong>Google Cloud</strong>
              <strong>Firebase</strong>
              <strong>Gemini</strong>
              <strong>NVIDIA</strong>
              <strong>FastAPI</strong>
            </div>
          </div>
        </section>

        <section className="ll-section ll-wrap" id="platform">
          <div className="ll-section-head">
            <span className="ll-kicker">THE PLATFORM</span>
            <h2>Education beyond<br/>connectivity.</h2>
            <p>
              Designed for students and educators in a world where
              reliable internet access is not always guaranteed.
            </p>
          </div>

          <div className="ll-feature-grid">
            {[
              ['01', 'Learn without reliable internet', 'Download supported lessons while connected and continue studying offline. Synchronize your progress when connectivity returns.'],
              ['02', 'Make progress visible', 'Interactive activities, learning streaks, XP and meaningful feedback.'],
              ['03', 'Empower educators', 'Create digital classrooms, organize content and assign learning modules.'],
              ['04', 'Intelligent content', 'Gemini generation and NVIDIA-assisted claim verification through our backend APIs.'],
            ].map(([number, title, description]) => (
              <article className="ll-card" key={number}>
                <span className="ll-card-number">{number}</span>
                <h3>{title}</h3>
                <p>{description}</p>
              </article>
            ))}
          </div>
        </section>

        <section className="ll-section ll-wrap ll-split" id="students">
          <div className="ll-product-art ll-student-art">
            <Phone index={3}/>
            <Phone index={4}/>
          </div>

          <div className="ll-product-copy">
            <span className="ll-kicker">FOR STUDENTS</span>
            <h2>No connection?<br/>Keep learning.</h2>
            <p>
              Your education should not stop when your internet
              connection does. Access downloaded lessons,
              complete activities and keep learning on
              supported devices.
            </p>
            <Check>Bite-sized interactive learning activities</Check>
            <Check>Personalized progress tracking</Check>
            <Check>Gamification and achievement rewards</Check>
            <Check>Offline study with downloaded learning modules</Check>

            <button className="ll-primary" onClick={() => router.push('/register')}>
              Begin your journey →
            </button>
          </div>
        </section>

        <section className="ll-section ll-wrap ll-split" id="educators">
          <div className="ll-product-copy">
            <span className="ll-kicker">FOR EDUCATORS</span>
            <h2>Reach students beyond<br/>the classroom.</h2>
            <p>
              Create learning opportunities that extend beyond
              connected classrooms. Assign downloadable
              educational content while connected and help
              students continue studying when internet
              access becomes unavailable.
            </p>

            <Check>Classroom and student management</Check>
            <Check>Structured learning modules</Check>
            <Check>Assignment management</Check>
            <Check>Progress and participation insights</Check>

            <button className="ll-primary" onClick={() => router.push('/login')}>
              Educator access →
            </button>
          </div>

          <div className="ll-product-art ll-teacher-art">
            <Phone index={6}/>
            <Phone index={7}/>
          </div>
        </section>

        <section className="ll-ai-section" id="technology">
          <div className="ll-wrap ll-ai-inner">
            <div className="ll-ai-copy">
              <span className="ll-kicker ll-light-kicker">ENGINEERED FOR INTELLIGENCE</span>
              <h2>Artificial intelligence.<br/>Real educational impact.</h2>
              <p>
                LearnLite combines scalable cloud infrastructure
                with AI-assisted educational content workflows,
                while keeping educators in control of approval.
              </p>
              <a href={API} target="_blank" rel="noreferrer" className="ll-white-button">
                Explore our API ↗
              </a>
            </div>

            <div className="ll-pipeline">
              {[
                ['01', 'Google Gemini', 'Structured content generation'],
                ['02', 'NVIDIA Nemotron', 'AI-assisted claim verification'],
                ['03', 'Educator review', 'Human-controlled approval'],
                ['04', 'Cloud Firestore', 'Persistent application data'],
              ].map(([n, name, description]) => (
                <div className="ll-pipeline-item" key={n}>
                  <span>{n}</span>
                  <div>
                    <strong>{name}</strong>
                    <small>{description}</small>
                  </div>
                </div>
              ))}
              <p className="ll-pipeline-note">
                Live backend AI workflow. AI authoring is currently API-based.
              </p>
            </div>
          </div>
        </section>

        <section className="ll-section ll-wrap">
          <div className="ll-section-head">
            <span className="ll-kicker">PRODUCT EXPERIENCE</span>
            <h2>See the difference.</h2>
            <p>Explore real application interfaces. Select a screen to enlarge it.</p>
          </div>

          <div className="ll-gallery">
            {shots.map(([file, label], index) => (
              <button
                key={file}
                className="ll-gallery-item"
                onClick={() => setSelected(index)}
                aria-label={'Enlarge ' + label}
              >
                <div className="ll-gallery-image">
                  <img src={'/brand/' + file} alt={label} loading="lazy"/>
                </div>
                <div className="ll-gallery-label">
                  <span>{label}</span><span>↗</span>
                </div>
              </button>
            ))}
          </div>
          <p className="ll-caption">
            Screenshots from the mobile-formatted web application.
            Offline functionality may vary by platform.
          </p>
        </section>

        <section className="ll-section ll-wrap" id="about">
          <div className="ll-mission">
            <div className="ll-sdg">
              <span>UNITED NATIONS</span>
              <strong>04</strong>
              <span>QUALITY EDUCATION</span>
            </div>
            <div>
              <span className="ll-kicker">OUR PURPOSE</span>
              <h2>Internet access should never<br/>determine access to education.</h2>
              <p>
                Millions of learners face connectivity barriers.
                LearnLite is designed to help bridge that gap
                by combining offline-first learning, digital
                classrooms and AI-assisted educational content,
                aligned with United Nations SDG 4: Quality Education.
              </p>
            </div>
          </div>
        </section>

        <section className="ll-section ll-wrap">
          <div className="ll-section-head">
            <span className="ll-kicker">THE BUILDERS</span>
            <h2>Five minds. One mission.</h2>
            <p>
              A multidisciplinary team from the MentorMe Collective
              Google Cloud Launchpad 2026 Cohort.
            </p>
          </div>

          <div className="ll-team-grid">
            {people.map(([initials, name, role, github]) => (
              <a
                className="ll-person"
                key={name}
                href={'https://github.com/' + github}
                target="_blank"
                rel="noreferrer"
              >
                <div className="ll-avatar">{initials}</div>
                <h3>{name}</h3>
                <p>{role}</p>
                <span>GitHub ↗</span>
              </a>
            ))}
          </div>
        </section>

        <section className="ll-wrap ll-final-section">
          <div className="ll-final">
            <span>THE FUTURE OF LEARNING STARTS HERE</span>
            <h2>Your connection may stop. Your education shouldn't.</h2>
            <p>Start learning online, or download the Android app for supported offline learning experiences.</p>
            <div className="ll-actions">
              <button className="ll-white-button" onClick={() => router.push('/register')}>
                Get started →
              </button>
              <a className="ll-outline-white" href={APK}>
                ↓ Download Android App
              </a>
            </div>
          </div>
        </section>

      </main>

      <footer className="ll-footer">
        <div className="ll-wrap">
          <div className="ll-footer-grid">
            <div>
              <Logo/>
              <p>
                Making quality education accessible beyond the
                limitations of internet connectivity.
              </p>
            </div>
            <div>
              <strong>Platform</strong>
              <a href="#students">Students</a>
              <a href="#educators">Educators</a>
              <a href={APK}>Android app</a>
            </div>
            <div>
              <strong>Resources</strong>
              <a href={GITHUB} target="_blank" rel="noreferrer">GitHub</a>
              <a href={API} target="_blank" rel="noreferrer">API documentation</a>
              <a href={MMC} target="_blank" rel="noreferrer">Capstone submission</a>
            </div>
            <div>
              <strong>LearnLite</strong>
              <a href="#about">Our mission</a>
              <a href="#technology">Technology</a>
              <button onClick={() => router.push('/login')}>Sign in</button>
            </div>
          </div>
          <div className="ll-footer-bottom">
            <span>© 2026 LearnLite Team.</span>
            <span>MentorMe Collective · Google Cloud Launchpad</span>
          </div>
        </div>
      </footer>

      {selected !== null && (
        <div
          className="ll-modal"
          role="dialog"
          aria-modal="true"
          aria-label={shots[selected][1]}
          onClick={() => setSelected(null)}
        >
          <button
            className="ll-modal-close"
            aria-label="Close screenshot"
            onClick={() => setSelected(null)}
          >✕</button>
          <img
            src={'/brand/' + shots[selected][0]}
            alt={shots[selected][1]}
            onClick={event => event.stopPropagation()}
          />
        </div>
      )}
    </div>
  );
}

const CSS = `
.ll-page{
  --navy:#0b1429;--blue:#2458eb;--muted:#627089;
  --line:#e4e9f2;--soft:#f5f7fb;
  width:100%;height:100%;overflow-y:auto;overflow-x:hidden;
  scroll-behavior:smooth;background:#fff;color:var(--navy);
  font-family:Inter,-apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;
  font-size:15px;line-height:1.65;
}
.ll-page *{box-sizing:border-box}
.ll-page h1,.ll-page h2,.ll-page h3,.ll-page p{margin:0}
.ll-page a{text-decoration:none;color:inherit}
.ll-page button{font:inherit;cursor:pointer}
.ll-page button,.ll-page a{touch-action:manipulation}
.ll-page button:focus-visible,.ll-page a:focus-visible{
  outline:3px solid #7ea1ff;outline-offset:4px
}
.ll-page section{scroll-margin-top:100px}
.ll-wrap{width:min(1200px,calc(100% - 64px));margin:auto}
.ll-blue{color:var(--blue)}
.ll-header{
  position:sticky;top:0;z-index:40;
  background:rgba(255,255,255,.96);
  backdrop-filter:blur(18px);border-bottom:1px solid var(--line)
}
.ll-nav{min-height:80px;display:flex;align-items:center;justify-content:space-between;gap:24px}
.ll-logo{display:inline-flex;align-items:center;gap:10px;font-size:25px;font-weight:800;letter-spacing:-1.3px}
.ll-logo img{display:block}
.ll-links,.ll-nav-actions,.ll-actions{display:flex;align-items:center;gap:24px}
.ll-links a,.ll-login{font-size:14px;font-weight:600;color:#475569}
.ll-links a:hover{color:var(--blue)}
.ll-nav-actions{gap:16px}
.ll-login,.ll-menu{background:none;border:0}
.ll-menu{display:none;font-size:24px;color:var(--navy)}
.ll-primary,.ll-secondary,.ll-white-button,.ll-outline-white{
  display:inline-flex;align-items:center;justify-content:center;
  gap:15px;padding:14px 24px;border-radius:9px;
  font-size:14px!important;font-weight:700!important;
  min-height:49px;transition:transform .2s,box-shadow .2s,background .2s;
}
.ll-primary{
  background:var(--blue);color:#fff!important;border:1px solid var(--blue);
  box-shadow:0 6px 16px #2458eb22
}
.ll-primary:hover{background:#1746ce;transform:translateY(-2px);box-shadow:0 10px 24px #2458eb33}
.ll-secondary{background:white;border:1px solid #d8e0ed;color:var(--navy)!important}
.ll-secondary:hover{background:var(--soft)}
.ll-hero{
  display:grid;grid-template-columns:1fr 1fr;
  align-items:center;gap:65px;padding-top:88px;padding-bottom:92px
}
.ll-hero-copy{min-width:0}
.ll-pill{
  display:inline-flex;align-items:center;gap:8px;
  color:var(--blue);background:#eef3ff;border:1px solid #dce6ff;
  font-weight:700;font-size:10px;letter-spacing:1.3px;
  padding:7px 12px;border-radius:30px
}
.ll-dot{display:inline-block;background:var(--blue);width:7px;height:7px;border-radius:50%}
.ll-hero h1{
  font-size:clamp(52px,5.5vw,83px);
  font-weight:800;line-height:1.03;letter-spacing:-.065em;
  margin:25px 0
}
.ll-gradient-text{color:var(--blue)}
.ll-lead{font-size:18px;line-height:1.8;color:var(--muted);max-width:540px}
.ll-actions{flex-wrap:wrap;gap:12px;margin-top:27px}
.ll-benefits{display:flex;flex-wrap:wrap;gap:16px;color:var(--muted);font-size:12px;font-weight:600;margin-top:28px}
.ll-hero-art{
  position:relative;min-height:550px;isolation:isolate;
  border:1px solid #e0e8fb;border-radius:30px;
  background:radial-gradient(circle at 70% 30%,#dce8ff,transparent 64%),#f4f7ff;
  overflow:hidden
}
.ll-orbit{position:absolute;border:1px solid #c9d8f8;border-radius:50%;z-index:-1}
.ll-orbit-one{width:520px;height:520px;left:-40px;top:20px}
.ll-orbit-two{width:410px;height:410px;left:45px;top:70px}
.ll-hero-label{position:absolute;top:24px;left:25px;display:flex;align-items:center;gap:8px;font-size:10px;font-weight:700;letter-spacing:1.2px;color:#466294}
.ll-phone{
  width:43%;border:6px solid #101b33;
  border-radius:25px;background:#fff;
  overflow:hidden;box-shadow:0 22px 50px #12265330;
}
.ll-phone img{width:100%;height:auto;display:block}
.ll-hero-art .ll-phone{position:absolute}
.ll-phone-main{left:11%;top:14%;z-index:3;transform:rotate(-7deg)}
.ll-phone-back{left:48%;top:19%;transform:rotate(9deg)}
.ll-float-card{
  display:flex;align-items:center;gap:12px;
  position:absolute;bottom:52px;left:20px;z-index:5;
  background:#fff;padding:14px 17px;border:1px solid #e2e8f0;
  border-radius:15px;box-shadow:0 10px 30px #11234418
}
.ll-float-card strong,.ll-float-card small{display:block}
.ll-float-card small{font-size:11px;color:var(--muted)}
.ll-float-icon{
  display:grid;place-items:center;width:38px;height:38px;
  border-radius:12px;background:#e9f1ff;color:var(--blue);font-weight:800
}
.ll-art-caption{position:absolute;bottom:15px;right:20px;font-size:10px;color:var(--muted)}
.ll-trust{border-block:1px solid var(--line);padding:32px 0}
.ll-trust p{text-align:center;font-size:10px;font-weight:700;letter-spacing:2px;color:#8793a6}
.ll-partners{display:flex;justify-content:space-around;gap:24px;flex-wrap:wrap;margin-top:22px}
.ll-partners strong{font-size:22px;letter-spacing:-.6px;color:#596579}
.ll-section{padding-top:88px;padding-bottom:45px}
.ll-section-head{text-align:center;max-width:720px;margin:0 auto 40px}
.ll-kicker{font-weight:750;font-size:11px;color:var(--blue);letter-spacing:1.8px}
.ll-page h2{font-size:clamp(32px,3.8vw,52px);line-height:1.13;letter-spacing:-.045em;font-weight:800;margin:12px 0 18px}
.ll-section-head p,.ll-product-copy p,.ll-mission p{font-size:17px;color:var(--muted);line-height:1.8}
.ll-feature-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:18px}
.ll-card{
  padding:28px;border:1px solid var(--line);border-radius:16px;
  transition:transform .2s,box-shadow .2s
}
.ll-card:hover{transform:translateY(-5px);box-shadow:0 15px 40px #182b5010}
.ll-card-number{
  display:grid;place-items:center;background:#eef3ff;color:var(--blue);
  width:46px;height:46px;border-radius:12px;font-weight:800;font-size:14px
}
.ll-card h3{font-size:20px;line-height:1.3;letter-spacing:-.5px;margin:20px 0 10px}
.ll-card p{font-size:14px;color:var(--muted);line-height:1.8}
.ll-split{display:grid;grid-template-columns:1fr 1fr;gap:70px;align-items:center}
.ll-product-art{
  min-height:440px;padding:30px;
  display:flex;align-items:center;justify-content:center;gap:15px;
  border-radius:25px;overflow:hidden;border:1px solid var(--line)
}
.ll-student-art{background:#eff5ff}
.ll-teacher-art{background:#f0f1fb}
.ll-product-art .ll-phone{width:44%;max-width:220px}
.ll-product-art .ll-phone:first-child{transform:translateY(-8px)}
.ll-product-art .ll-phone:last-child{transform:translateY(8px)}
.ll-product-copy p{margin-bottom:25px}
.ll-check{display:flex;align-items:center;gap:12px;margin:13px 0;color:#34445d;font-size:15px}
.ll-check span{background:#edf3ff;color:var(--blue);width:24px;height:24px;border-radius:50%;display:grid;place-items:center;font-weight:800}
.ll-product-copy .ll-primary{margin-top:22px}
.ll-ai-section{background:#0b1429;color:#fff;margin-top:90px;padding:85px 0}
.ll-ai-inner{display:grid;grid-template-columns:1fr 1fr;align-items:center;gap:70px}
.ll-light-kicker{color:#9ab5ff}
.ll-ai-copy p{color:#adbad0;font-size:17px;line-height:1.8;margin-bottom:25px}
.ll-white-button{background:#fff;border:1px solid #fff;color:#15316d!important}
.ll-white-button:hover{transform:translateY(-2px)}
.ll-pipeline{background:#111e37;border:1px solid #2a3955;padding:25px;border-radius:20px}
.ll-pipeline-item{
  display:flex;gap:18px;align-items:center;
  padding:16px;background:#172641;border:1px solid #30405d;
  border-radius:12px;margin-bottom:12px
}
.ll-pipeline-item>span{color:#a6bbff;font-weight:700;font-size:12px}
.ll-pipeline-item strong,.ll-pipeline-item small{display:block}
.ll-pipeline-item small{color:#aab8ce;font-size:12px;margin-top:3px}
.ll-pipeline-note{font-size:11px;color:#aab8ce}
.ll-gallery{display:grid;grid-template-columns:repeat(4,1fr);gap:20px}
.ll-gallery-item{
  width:100%;background:#fff;text-align:left;
  border:1px solid var(--line);border-radius:16px;
  padding:10px;transition:transform .2s,box-shadow .2s
}
.ll-gallery-item:hover{transform:translateY(-4px);box-shadow:0 12px 35px #10213e12}
.ll-gallery-image{background:#f5f7fb;height:320px;border-radius:10px;overflow:hidden;display:flex;align-items:center;justify-content:center}
.ll-gallery-image img{height:100%;max-width:100%;object-fit:contain}
.ll-gallery-label{display:flex;justify-content:space-between;gap:10px;padding:13px 3px;color:var(--navy);font-size:13px;font-weight:650}
.ll-caption{font-size:12px;color:var(--muted);text-align:center;margin-top:18px!important}
.ll-mission{background:#f5f7fb;border:1px solid var(--line);padding:55px;border-radius:24px;display:grid;grid-template-columns:230px 1fr;gap:55px;align-items:center}
.ll-sdg{background:#b91c35;border-radius:18px;padding:25px;color:white;display:flex;flex-direction:column}
.ll-sdg strong{font-size:95px;letter-spacing:-6px;line-height:1.2}
.ll-sdg span{font-size:10px;font-weight:700;letter-spacing:1.5px}
.ll-team-grid{display:grid;grid-template-columns:repeat(5,1fr);gap:14px}
.ll-person{text-align:center;border:1px solid var(--line);border-radius:16px;padding:24px 14px;transition:background .2s}
.ll-person:hover{background:#f7f9ff}
.ll-avatar{display:grid;place-items:center;width:64px;height:64px;border-radius:50%;margin:0 auto 15px;background:#edf2ff;color:var(--blue);font-size:20px;font-weight:750}
.ll-person h3{font-size:15px;line-height:1.4;margin:8px 0}
.ll-person p{font-size:12px;color:var(--muted);line-height:1.5;min-height:38px}
.ll-person>span{font-size:12px;color:var(--blue);font-weight:650;display:block;margin-top:12px}
.ll-final-section{padding-top:40px;padding-bottom:85px}
.ll-final{
  background:linear-gradient(120deg,#1438a7,#2458eb);
  color:#fff;text-align:center;padding:70px 30px;border-radius:26px
}
.ll-final>span{font-size:10px;letter-spacing:2px;font-weight:700;color:#c9d8ff}
.ll-final p{color:#dce6ff;font-size:17px}
.ll-final .ll-actions{justify-content:center}
.ll-outline-white{border:1px solid #ffffff66;color:#fff!important}
.ll-outline-white:hover{background:#ffffff15}
.ll-footer{background:#f8faff;border-top:1px solid var(--line);padding:50px 0 25px}
.ll-footer-grid{display:grid;grid-template-columns:2fr 1fr 1fr 1fr;gap:35px}
.ll-footer-grid>div{display:flex;flex-direction:column;align-items:flex-start;gap:11px}
.ll-footer-grid p{font-size:13px;color:var(--muted);max-width:250px}
.ll-footer-grid strong{font-size:14px}
.ll-footer-grid a:not(.ll-logo),.ll-footer-grid button{font-size:13px;color:var(--muted);background:none;border:0;padding:0}
.ll-footer-grid a:hover,.ll-footer-grid button:hover{color:var(--blue)}
.ll-footer-bottom{display:flex;justify-content:space-between;gap:15px;border-top:1px solid var(--line);padding-top:22px;margin-top:40px;font-size:12px;color:var(--muted)}
.ll-modal{position:fixed;inset:0;z-index:200;background:#071126e8;display:flex;align-items:center;justify-content:center;padding:25px}
.ll-modal img{max-width:90vw;max-height:86vh;object-fit:contain;border-radius:14px}
.ll-modal-close{position:absolute;top:20px;right:25px;background:#fff;border:0;border-radius:50%;width:42px;height:42px;font-size:18px!important}
@media(max-width:1050px){
 .ll-links{gap:15px}
 .ll-hero{gap:35px}
 .ll-hero-art{min-height:480px}
 .ll-feature-grid{grid-template-columns:repeat(2,1fr)}
 .ll-team-grid{grid-template-columns:repeat(3,1fr)}
 .ll-split,.ll-ai-inner{gap:35px}
}
@media(max-width:850px){
 .ll-wrap{width:calc(100% - 36px)}
 .ll-menu{display:block}
 .ll-links{display:none}
 .ll-links.ll-open{display:flex;position:absolute;top:80px;left:0;right:0;background:white;border-bottom:1px solid var(--line);padding:25px;flex-direction:column;align-items:flex-start}
 .ll-hero,.ll-split,.ll-ai-inner{grid-template-columns:1fr}
 .ll-hero{padding-top:48px;padding-bottom:55px}
 .ll-hero-art{min-height:540px;max-width:600px;width:100%;margin:auto}
 .ll-hero h1{font-size:clamp(48px,9vw,72px)}
 .ll-product-art{min-height:370px}
 .ll-gallery{grid-template-columns:repeat(2,1fr)}
 .ll-mission{grid-template-columns:1fr;padding:30px;gap:25px}
 .ll-sdg{max-width:200px}
 .ll-footer-grid{grid-template-columns:repeat(2,1fr)}
}
@media(max-width:480px){
 .ll-nav{gap:10px;min-height:70px}
 .ll-logo{font-size:21px;gap:7px}
 .ll-logo img{width:34px;height:34px}
 .ll-nav-cta{display:none}
 .ll-links.ll-open{top:70px}
 .ll-nav-actions{gap:12px}
 .ll-hero-art{min-height:370px}
 .ll-hero-label{font-size:8px;top:17px;left:15px}
 .ll-phone{border-width:4px;border-radius:19px}
 .ll-float-card{padding:10px;left:12px;bottom:30px;font-size:11px}
 .ll-float-icon{width:28px;height:28px}
 .ll-art-caption{bottom:8px}
 .ll-feature-grid{grid-template-columns:1fr}
 .ll-team-grid{grid-template-columns:repeat(2,1fr)}
 .ll-gallery{gap:10px}
 .ll-gallery-image{height:240px}
 .ll-gallery-label{font-size:11px}
 .ll-product-art{min-height:300px;padding:18px}
 .ll-section{padding-top:55px;padding-bottom:20px}
 .ll-ai-section{margin-top:55px;padding:50px 0}
 .ll-partners strong{font-size:17px}
 .ll-footer-grid{gap:28px}
 .ll-footer-bottom{flex-direction:column}
 .ll-final{padding:45px 20px}
}
@media(prefers-reduced-motion:reduce){
 .ll-page{scroll-behavior:auto}
 .ll-page *{transition:none!important}
}

/* Offline-first messaging and download refinement */

.ll-hero h1{
  font-size:clamp(48px,5.2vw,76px);
  letter-spacing:-.055em;
}

.ll-nav-download{
  display:inline-flex;
  align-items:center;
  white-space:nowrap;
  color:#2458eb!important;
  font-weight:700;
  font-size:13px;
}

.ll-download{
  border-color:#bacbf5;
  color:#2458eb!important;
}

.ll-download span{
  font-size:20px;
  font-weight:800;
}

.ll-download:hover{
  background:#eef3ff;
  border-color:#2458eb;
}

.ll-nav{
  gap:18px;
}

.ll-links{
  gap:16px;
}

.ll-nav-actions{
  gap:12px;
}

@media(max-width:1150px){
  .ll-nav-cta{display:none}
}

@media(max-width:850px){
  .ll-hero h1{
    font-size:clamp(42px,8vw,65px)
  }
}

@media(max-width:560px){
  .ll-nav-download{display:none}
  .ll-hero h1{
    font-size:clamp(40px,10vw,52px)
  }
  .ll-hero .ll-actions{
    align-items:stretch;
    flex-direction:column;
  }
  .ll-hero .ll-actions>*{
    width:100%;
  }
}

`;

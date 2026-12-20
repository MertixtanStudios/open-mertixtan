// Open Mertixtan - tek EXE başlatıcı (Mertixtan Studios)
// İçinde kurulum, ayarlar ve MIMO indirme betikleri (.bat + .ps1) ve Mertixtan yaması gömülüdür.
// Açılınca bunları %LOCALAPPDATA%\Mertixtan\scripts klasörüne çıkarır ve düğmelerle çalıştırır.
// Open Ultron (Nitish, Apache-2.0) üzerine kuruludur.
// .NET Framework 4 csc ile derlenir (C# 5): string interpolation vb. yok.
using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Reflection;
using System.Windows.Forms;

[assembly: AssemblyTitle("Open Mertixtan")]
[assembly: AssemblyProduct("Open Mertixtan")]
[assembly: AssemblyCompany("Mertixtan Studios")]
[assembly: AssemblyCopyright("Mertixtan Studios. Open Ultron (Apache-2.0) tabanli.")]
[assembly: AssemblyVersion("1.0.0.0")]
[assembly: AssemblyFileVersion("1.0.0.0")]

namespace OpenMertixtan
{
    public class Baslatici : Form
    {
        static readonly string[] Dosyalar = {
            "ortak.ps1", "kur.ps1", "ayarlar.ps1", "mimo.ps1", "mertixtan.patch",
            "kur.bat", "ayarlar.bat", "mimo-2b.bat", "mimo-4b.bat", "baslat.bat"
        };
        static readonly Color Mavi = Color.FromArgb(47, 139, 255);
        static readonly Color Arka = Color.FromArgb(7, 12, 22);
        static readonly Color Kutu = Color.FromArgb(16, 28, 50);
        static readonly Color Yazi = Color.FromArgb(230, 237, 247);
        static readonly Color Soluk = Color.FromArgb(150, 168, 196);

        readonly string anaKlasor;
        readonly string betikKlasor;
        readonly Label durum;

        [STAThread]
        static void Main()
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new Baslatici());
        }

        public Baslatici()
        {
            anaKlasor = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Mertixtan");
            betikKlasor = Path.Combine(anaKlasor, "scripts");

            Text = "Open Mertixtan";
            StartPosition = FormStartPosition.CenterScreen;
            FormBorderStyle = FormBorderStyle.FixedSingle;
            MaximizeBox = false;
            ClientSize = new Size(460, 560);
            BackColor = Arka;
            ForeColor = Yazi;
            Font = new Font("Segoe UI", 10f);
            try { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); } catch { }

            Etiket("M·E·R·T·I·X·T·A·N", 24, 20, 412, 30, 18f, FontStyle.Bold, Mavi);
            Etiket("Open Mertixtan · Mertixtan Studios", 24, 56, 412, 22, 10f, FontStyle.Regular, Soluk);
            durum = Etiket("", 24, 84, 412, 40, 9f, FontStyle.Regular, Soluk);

            int y = 132;
            Dugme("▶  Mertixtan'ı başlat", y, true, delegate { Calistir("baslat.bat", true); }); y += 52;
            Dugme("⟳  Kur / Güncelle", y, false, delegate { Calistir("kur.bat", false); }); y += 52;
            Dugme("⚙  Model ve API anahtarı (Gemini, Groq, yerel, sunucu)", y, false, delegate { Calistir("ayarlar.bat", true); }); y += 52;
            Dugme("⬇  MIMO 2B indir  ·  hızlı, 1,3 GB", y, false, delegate { Calistir("mimo-2b.bat", false); }); y += 52;
            Dugme("⬇  MIMO 4B indir  ·  daha akıllı, 2,7 GB", y, false, delegate { Calistir("mimo-4b.bat", false); }); y += 52;
            Dugme("📁  Betik klasörünü aç", y, false, delegate { Ac(betikKlasor); }); y += 60;

            Baglanti("mertixtanstudios.com", 24, y, "https://mertixtanstudios.com");
            Baglanti("GitHub: open-mertixtan", 240, y, "https://github.com/MertixtanStudios/open-mertixtan");
            y += 30;
            Etiket("Open Ultron (Nitish) üzerine kurulu · Apache-2.0", 24, y, 412, 20, 8.5f, FontStyle.Regular, Soluk);

            try
            {
                Cikar();
                KendiniKopyala();
            }
            catch (Exception e)
            {
                MessageBox.Show("Dosyalar hazırlanamadı: " + e.Message, "Mertixtan", MessageBoxButtons.OK, MessageBoxIcon.Error);
            }
            DurumuGoster();
            Activated += delegate { DurumuGoster(); };
        }

        Label Etiket(string metin, int x, int y, int w, int h, float boy, FontStyle stil, Color renk)
        {
            var l = new Label();
            l.Text = metin; l.Location = new Point(x, y); l.Size = new Size(w, h);
            l.Font = new Font("Segoe UI", boy, stil); l.ForeColor = renk; l.BackColor = Color.Transparent;
            Controls.Add(l);
            return l;
        }

        void Dugme(string metin, int y, bool ana, EventHandler tikla)
        {
            var b = new Button();
            b.Text = metin; b.Location = new Point(24, y); b.Size = new Size(412, 42);
            b.TextAlign = ContentAlignment.MiddleLeft; b.Padding = new Padding(10, 0, 0, 0);
            b.FlatStyle = FlatStyle.Flat; b.FlatAppearance.BorderColor = Mavi;
            b.FlatAppearance.MouseOverBackColor = Color.FromArgb(28, 60, 110);
            b.BackColor = ana ? Mavi : Kutu; b.ForeColor = Color.White; b.Cursor = Cursors.Hand;
            b.Click += tikla;
            Controls.Add(b);
        }

        void Baglanti(string metin, int x, int y, string url)
        {
            var l = new LinkLabel();
            l.Text = metin; l.Location = new Point(x, y); l.Size = new Size(200, 22);
            l.LinkColor = Mavi; l.ActiveLinkColor = Color.White; l.VisitedLinkColor = Mavi;
            l.LinkClicked += delegate { Ac(url); };
            Controls.Add(l);
        }

        void Cikar()
        {
            Directory.CreateDirectory(betikKlasor);
            var asm = Assembly.GetExecutingAssembly();
            foreach (var ad in Dosyalar)
            {
                using (var s = asm.GetManifestResourceStream(ad))
                {
                    if (s == null) throw new FileNotFoundException("EXE içinde yok: " + ad);
                    using (var f = File.Create(Path.Combine(betikKlasor, ad))) s.CopyTo(f);
                }
            }
        }

        void KendiniKopyala()
        {
            // Kısayol simgesi ve sonraki açılışlar için EXE'nin bir kopyası.
            string hedef = Path.Combine(anaKlasor, "Mertixtan.exe");
            string kaynak = Application.ExecutablePath;
            if (string.Equals(Path.GetFullPath(kaynak), Path.GetFullPath(hedef), StringComparison.OrdinalIgnoreCase)) return;
            try { File.Copy(kaynak, hedef, true); } catch (IOException) { }
        }

        void DurumuGoster()
        {
            string kok = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), "OpenUltron");
            bool kurulu = File.Exists(Path.Combine(kok, @".venv\Scripts\pythonw.exe"));
            string bas = "";
            try { bas = File.ReadAllText(Path.Combine(kok, @".git\HEAD")).Trim(); } catch { }
            bool mx = bas.EndsWith("/mertixtan");
            bool mimo = Directory.Exists(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "MIMO-Yerel"));
            if (!kurulu) durum.Text = "Durum: kurulu değil. Önce \"Kur / Güncelle\".";
            else if (!mx) durum.Text = "Durum: Open Ultron kurulu, Mertixtan güncellemesi yok. \"Kur / Güncelle\" ile uygulayın.";
            else durum.Text = "Durum: Mertixtan kurulu." + (mimo ? " MIMO yerel model klasörü var." : "");
        }

        void Calistir(string bat, bool gizli)
        {
            string yol = Path.Combine(betikKlasor, bat);
            if (!File.Exists(yol)) { MessageBox.Show("Bulunamadı: " + yol, "Mertixtan"); return; }
            var p = new ProcessStartInfo("cmd.exe", "/c \"\"" + yol + "\"\"");
            p.WorkingDirectory = betikKlasor;
            p.UseShellExecute = !gizli;
            p.CreateNoWindow = gizli;
            if (gizli) p.WindowStyle = ProcessWindowStyle.Hidden;
            try { Process.Start(p); }
            catch (Exception e) { MessageBox.Show("Çalıştırılamadı: " + e.Message, "Mertixtan"); }
        }

        static void Ac(string hedef)
        {
            try { Process.Start(hedef); } catch { }
        }
    }
}

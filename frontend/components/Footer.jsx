import { ShieldCheck, Lock } from "lucide-react";

export default function Footer({ authenticated }) {
  return (
    <footer className="bg-[#000000] border-t border-[#1E1E1E] pt-16 pb-10">
      <div className="max-w-[1200px] mx-auto px-6">
        <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-5 gap-6">
          <div>
            <h4 className="font-body text-[13px] font-medium text-white mb-3">
              Cester
            </h4>
            <a
              href="#hero"
              className="block text-[13px] text-[#999999] hover:text-white py-0.5"
            >
              Code Workbench
            </a>
            <a
              href="#features"
              className="block text-[13px] text-[#999999] hover:text-white py-0.5"
            >
              Feature Cards
            </a>
          </div>
          <div>
            <h4 className="font-body text-[13px] font-medium text-white mb-3">
              Capabilities
            </h4>
            <a
              href="#features"
              className="block text-[13px] text-[#999999] hover:text-white py-0.5"
            >
              Bug &amp; Edge-Case Review
            </a>
            <a
              href="#features"
              className="block text-[13px] text-[#999999] hover:text-white py-0.5"
            >
              Automated Unit Tests
            </a>
          </div>
          <div>
            <h4 className="font-body text-[13px] font-medium text-white mb-3">
              Research
            </h4>
            <a
              href="#samples"
              className="block text-[13px] text-[#999999] hover:text-white py-0.5"
            >
              Dialogue Samples
            </a>
            <a
              href="#methods"
              className="block text-[13px] text-[#999999] hover:text-white py-0.5"
            >
              Methods &amp; Limitations
            </a>
          </div>
          <div>
            <h4 className="font-body text-[13px] font-medium text-white mb-3">
              Workspace
            </h4>
            <a
              href="#workspace"
              className="block text-[13px] text-[#999999] hover:text-white py-0.5"
            >
              Usage &amp; Credits
            </a>
            <a
              href="#history"
              className="block text-[13px] text-[#999999] hover:text-white py-0.5"
            >
              Saved Sessions
            </a>
          </div>
          <div>
            <h4 className="font-body text-[13px] font-medium text-white mb-3">
              Access
            </h4>
            <span className="block text-[13px] text-[#999999] py-0.5">
              Guest Preview
            </span>
            <span className="block text-[13px] text-[#999999] py-0.5">
              Google Sign-In
            </span>
          </div>
        </div>

        <div className="mt-12 pt-6 border-t border-[#1E1E1E] flex flex-wrap items-center justify-between gap-4">
          <span className="inline-flex items-center gap-2 font-mono-code text-[12px] text-[#999999]">
            <span
              className={`w-2 h-2 rounded-full ${
                authenticated ? "bg-[#00BB88]" : "bg-[#0099FF]"
              }`}
            />
            {authenticated
              ? "Account signed in · Session history active"
              : "Guest preview · Sign in to save your sessions"}
          </span>
          <div className="flex items-center gap-4 text-[12px] text-[#666666]">
            <span className="inline-flex items-center gap-1">
              <ShieldCheck className="w-3.5 h-3.5" />
              Protected Sessions
            </span>
            <span className="inline-flex items-center gap-1">
              <Lock className="w-3.5 h-3.5" />
              Private Code Analysis
            </span>
          </div>
        </div>
      </div>
    </footer>
  );
}

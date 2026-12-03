import "./globals.css";

export const metadata = {
  title: "Cester · Conversational AI Code Testing",
  description:
    "Introducing Cester: an AI coding assistant that analyzes code, debugs edge cases, and generates unit tests in dialogue.",
    icons: {
        icon: "/favicon.ico", // or "/images/icon.svg"
    },
};

export default function RootLayout({ children }) {
  return (
    <html lang="en" className="dark" suppressHydrationWarning={true}>
      <head>
        <link rel="preconnect" href="https://fonts.googleapis.com" />
        <link
          rel="preconnect"
          href="https://fonts.gstatic.com"
          crossOrigin="anonymous"
        />
        <link
          href="https://fonts.googleapis.com/css2?family=Rubik:wght@400;500;700&family=Inter:wght@400;500;700&family=JetBrains+Mono:wght@400;700&display=swap"
          rel="stylesheet"
        />
      </head>
      <body className="min-h-screen bg-[#000000] text-[#FFFFFF] antialiased selection:bg-[#0099FF]/30 selection:text-white">
        {children}
      </body>
    </html>
  );
}
